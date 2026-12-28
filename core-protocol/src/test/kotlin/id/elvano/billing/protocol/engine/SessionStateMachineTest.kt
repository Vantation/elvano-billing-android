package id.elvano.billing.protocol.engine

import id.elvano.billing.protocol.message.CommandPayload
import id.elvano.billing.protocol.model.BillingMode
import id.elvano.billing.protocol.model.ConsoleType
import id.elvano.billing.protocol.model.ErrorCode
import id.elvano.billing.protocol.model.SessionStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SessionStateMachineTest {
    private fun start(
        machine: SessionStateMachine,
        mode: BillingMode = BillingMode.FIXED,
        minutes: Int? = 60,
        at: Long = 1_000L
    ): CommandResult = machine.execute(
        CommandPayload.Start("start-1", "UNIT-01", mode, ConsoleType.PS4, minutes),
        at
    )

    @Test
    fun startCreatesRunningSessionAndSwitchesHdmiOnce() {
        val machine = SessionStateMachine("UNIT-01")
        val result = assertIs<CommandResult.Accepted>(start(machine))
        assertEquals(SessionStatus.RUNNING, result.state.status)
        assertEquals(1L, result.state.revision)
        assertEquals(listOf(SessionEffect.SwitchHdmiInput(ConsoleType.PS4)), result.effects)
    }

    @Test
    fun extendNeverEmitsHdmiSwitchEffect() {
        val machine = SessionStateMachine("UNIT-01")
        start(machine)
        val result = assertIs<CommandResult.Accepted>(
            machine.execute(CommandPayload.Extend("extend-1", 30), 2_000L)
        )
        assertTrue(result.effects.none { it is SessionEffect.SwitchHdmiInput })
        assertEquals(90L * 60_000L, result.state.totalDurationMs)
    }

    @Test
    fun reduceThatWouldMakeRemainingTimeZeroIsRejected() {
        val machine = SessionStateMachine("UNIT-01")
        start(machine, minutes = 30, at = 10_000L)
        val result = machine.execute(CommandPayload.Reduce("reduce-1", 30), 10_000L)
        assertIs<CommandResult.Rejected>(result)
        assertEquals(ErrorCode.REDUCTION_EXCEEDS_REMAINING, (result as CommandResult.Rejected).code)
        assertEquals(30L * 60_000L, machine.state.totalDurationMs)
    }

    @Test
    fun rebootMovesRunningSessionToPausedRecovery() {
        val machine = SessionStateMachine("UNIT-01")
        start(machine, minutes = 60, at = 100_000L)
        val recovered = machine.recoverAfterReboot()
        assertEquals(SessionStatus.PAUSED_RECOVERY, recovered.status)
        assertEquals(null, recovered.lastResumedAtElapsedRealtimeMs)
        assertIs<CommandResult.Accepted>(
            machine.execute(CommandPayload.ConfirmRecovery("confirm-1"), 5L)
        )
        assertEquals(SessionStatus.RUNNING, machine.state.status)
    }

    @Test
    fun resetToIdleIncrementsRevisionAndFinalStateCannotBeResumed() {
        val machine = SessionStateMachine("UNIT-01")
        start(machine)
        assertIs<CommandResult.Accepted>(
            machine.execute(CommandPayload.Stop("stop-1"), 2_000L)
        )
        val finalRevision = machine.state.revision
        assertTrue(machine.state.finalized)
        assertIs<CommandResult.Rejected>(
            machine.execute(CommandPayload.Resume("resume-1"), 3_000L)
        )
        val reset = assertIs<CommandResult.Accepted>(
            machine.execute(CommandPayload.ResetToIdle("reset-1"), 4_000L)
        )
        assertEquals(SessionStatus.IDLE, reset.state.status)
        assertEquals(finalRevision + 1L, reset.state.revision)
        assertTrue(!reset.state.finalized)
    }

    @Test
    fun openBillingStartsAtSixHoursAndCannotExceedTwelveHourCap() {
        val machine = SessionStateMachine("UNIT-01")
        val started = assertIs<CommandResult.Accepted>(
            start(machine, mode = BillingMode.OPEN, minutes = null)
        )
        assertEquals(360L * 60_000L, started.state.totalDurationMs)
        val extended = assertIs<CommandResult.Accepted>(
            machine.execute(CommandPayload.Extend("extend-cap", 360), 2_000L)
        )
        assertEquals(720L * 60_000L, extended.state.totalDurationMs)
        val rejected = assertIs<CommandResult.Rejected>(
            machine.execute(CommandPayload.Extend("over-cap", 1), 3_000L)
        )
        assertEquals(ErrorCode.DURATION_LIMIT_EXCEEDED, rejected.code)
    }
}
