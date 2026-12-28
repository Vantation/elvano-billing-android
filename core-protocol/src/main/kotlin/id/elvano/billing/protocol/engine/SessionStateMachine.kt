package id.elvano.billing.protocol.engine

import id.elvano.billing.protocol.message.CommandPayload
import id.elvano.billing.protocol.model.BillingConfig
import id.elvano.billing.protocol.model.BillingMode
import id.elvano.billing.protocol.model.ConsoleType
import id.elvano.billing.protocol.model.ErrorCode
import id.elvano.billing.protocol.model.SessionEndReason
import id.elvano.billing.protocol.model.SessionState
import id.elvano.billing.protocol.model.SessionStatus
import id.elvano.billing.protocol.model.WarningStage

sealed interface SessionEffect {
    data class SwitchHdmiInput(val consoleType: ConsoleType) : SessionEffect
}

sealed interface CommandResult {
    data class Accepted(val state: SessionState, val effects: List<SessionEffect> = emptyList()) : CommandResult
    data class Rejected(val code: ErrorCode, val message: String) : CommandResult
}

class SessionStateMachine(
    unitId: String,
    private val config: BillingConfig = BillingConfig()
) {
    var state: SessionState = SessionState(unitId = unitId)
        private set

    @Synchronized
    fun execute(command: CommandPayload, nowElapsedRealtimeMs: Long): CommandResult {
        if (command.commandId.isBlank()) return reject(ErrorCode.INVALID_COMMAND, "commandId wajib diisi")
        return when (command) {
            is CommandPayload.Start -> start(command, nowElapsedRealtimeMs)
            is CommandPayload.Pause -> pause(nowElapsedRealtimeMs)
            is CommandPayload.Resume -> resume(nowElapsedRealtimeMs, false)
            is CommandPayload.ConfirmRecovery -> resume(nowElapsedRealtimeMs, true)
            is CommandPayload.Extend -> extend(command.additionalMinutes, nowElapsedRealtimeMs)
            is CommandPayload.Reduce -> reduce(command.minutes, nowElapsedRealtimeMs)
            is CommandPayload.Stop -> stop(command.reason, nowElapsedRealtimeMs)
            is CommandPayload.ResetToIdle -> reset()
        }
    }

    @Synchronized
    fun restoreCheckpoint(checkpoint: SessionState): SessionState {
        require(checkpoint.unitId == state.unitId)
        state = checkpoint
        return state
    }

    @Synchronized
    fun recoverAfterReboot(): SessionState {
        if (state.status == SessionStatus.RUNNING || state.status == SessionStatus.WARNING) {
            state = state.copy(
                status = SessionStatus.PAUSED_RECOVERY,
                lastResumedAtElapsedRealtimeMs = null,
                revision = state.revision + 1L
            )
        }
        return state
    }

    @Synchronized
    fun refresh(nowElapsedRealtimeMs: Long): SessionState {
        if (state.finalized || state.status == SessionStatus.IDLE ||
            state.status == SessionStatus.PAUSED || state.status == SessionStatus.PAUSED_RECOVERY
        ) return state

        if (state.currentRemainingMs(nowElapsedRealtimeMs) <= 0L) {
            state = state.copy(
                status = SessionStatus.EXPIRED,
                accumulatedElapsedMs = state.currentElapsedMs(nowElapsedRealtimeMs),
                lastResumedAtElapsedRealtimeMs = null,
                finalized = true,
                endReason = SessionEndReason.TIME_EXPIRED,
                revision = state.revision + 1L
            )
            return state
        }

        val remaining = state.currentRemainingMs(nowElapsedRealtimeMs)
        val stage = when {
            remaining <= config.warningOneMinuteMs -> WarningStage.ONE_MINUTE
            remaining <= config.warningFiveMinutesMs -> WarningStage.FIVE_MINUTES
            else -> WarningStage.NONE
        }
        val status = if (stage == WarningStage.NONE) SessionStatus.RUNNING else SessionStatus.WARNING
        if (status != state.status || stage != state.warningStage) {
            state = state.copy(status = status, warningStage = stage, revision = state.revision + 1L)
        }
        return state
    }

    private fun start(command: CommandPayload.Start, now: Long): CommandResult {
        if (state.status != SessionStatus.IDLE || state.finalized) {
            return reject(if (state.finalized) ErrorCode.SESSION_FINALIZED else ErrorCode.INVALID_STATE, "Unit tidak idle")
        }
        if (command.unitId != state.unitId) return reject(ErrorCode.INVALID_COMMAND, "unitId tidak cocok")
        val durationMs = when (command.billingMode) {
            BillingMode.FIXED -> {
                val minutes = command.durationMinutes ?: return reject(ErrorCode.INVALID_DURATION, "Durasi fixed wajib diisi")
                if (minutes < config.minimumMinutes || minutes > config.hardCapMinutes) {
                    return reject(ErrorCode.INVALID_DURATION, "Durasi harus " + config.minimumMinutes + "-" + config.hardCapMinutes + " menit")
                }
                minutes * 60_000L
            }
            BillingMode.OPEN -> config.openBillingDefaultMaxMs
        }
        state = SessionState(
            unitId = command.unitId,
            status = SessionStatus.RUNNING,
            billingMode = command.billingMode,
            consoleType = command.consoleType,
            startedAtElapsedRealtimeMs = now,
            lastResumedAtElapsedRealtimeMs = now,
            totalDurationMs = durationMs,
            revision = state.revision + 1L
        )
        return CommandResult.Accepted(state, listOf(SessionEffect.SwitchHdmiInput(command.consoleType)))
    }

    private fun pause(now: Long): CommandResult {
        if (state.finalized) return reject(ErrorCode.SESSION_FINALIZED, "Sesi sudah final")
        if (state.status != SessionStatus.RUNNING && state.status != SessionStatus.WARNING) {
            return reject(ErrorCode.INVALID_STATE, "Sesi tidak sedang berjalan")
        }
        state = state.copy(
            status = SessionStatus.PAUSED,
            accumulatedElapsedMs = state.currentElapsedMs(now),
            lastResumedAtElapsedRealtimeMs = null,
            revision = state.revision + 1L
        )
        return accepted()
    }

    private fun resume(now: Long, recovery: Boolean): CommandResult {
        if (state.finalized) return reject(ErrorCode.SESSION_FINALIZED, "Sesi sudah final")
        val expected = if (recovery) SessionStatus.PAUSED_RECOVERY else SessionStatus.PAUSED
        if (state.status != expected) return reject(ErrorCode.INVALID_STATE, "Status sesi tidak sesuai")
        state = state.copy(
            status = SessionStatus.RUNNING,
            lastResumedAtElapsedRealtimeMs = now,
            warningStage = WarningStage.NONE,
            revision = state.revision + 1L
        )
        return accepted()
    }

    private fun extend(minutes: Int, now: Long): CommandResult {
        if (state.finalized) return reject(ErrorCode.SESSION_FINALIZED, "Sesi sudah final")
        if (state.status !in setOf(SessionStatus.RUNNING, SessionStatus.WARNING, SessionStatus.PAUSED, SessionStatus.PAUSED_RECOVERY)) {
            return reject(ErrorCode.INVALID_STATE, "Sesi tidak dapat diperpanjang")
        }
        if (minutes <= 0) return reject(ErrorCode.INVALID_DURATION, "Penambahan durasi harus positif")
        val addition = minutes * 60_000L
        if (state.totalDurationMs + addition > config.hardCapMs) {
            return reject(ErrorCode.DURATION_LIMIT_EXCEEDED, "Melebihi hard cap " + config.hardCapMinutes + " menit")
        }
        state = state.copy(
            totalDurationMs = state.totalDurationMs + addition,
            warningStage = WarningStage.NONE,
            status = if (state.status == SessionStatus.WARNING) SessionStatus.RUNNING else state.status,
            revision = state.revision + 1L
        )
        return accepted()
    }

    private fun reduce(minutes: Int, now: Long): CommandResult {
        if (state.finalized) return reject(ErrorCode.SESSION_FINALIZED, "Sesi sudah final")
        if (state.status !in setOf(SessionStatus.RUNNING, SessionStatus.WARNING, SessionStatus.PAUSED, SessionStatus.PAUSED_RECOVERY)) {
            return reject(ErrorCode.INVALID_STATE, "Sesi tidak dapat dikurangi")
        }
        if (minutes <= 0) return reject(ErrorCode.INVALID_DURATION, "Pengurangan durasi harus positif")
        val reduction = minutes * 60_000L
        if (reduction >= state.currentRemainingMs(now)) {
            return reject(ErrorCode.REDUCTION_EXCEEDS_REMAINING, "Sisa waktu harus tetap lebih dari nol")
        }
        state = state.copy(
            totalDurationMs = state.totalDurationMs - reduction,
            warningStage = WarningStage.NONE,
            status = if (state.status == SessionStatus.WARNING) SessionStatus.RUNNING else state.status,
            revision = state.revision + 1L
        )
        return accepted()
    }

    private fun stop(reason: SessionEndReason, now: Long): CommandResult {
        if (state.finalized) return reject(ErrorCode.SESSION_FINALIZED, "Sesi sudah final")
        if (state.status == SessionStatus.IDLE) return reject(ErrorCode.INVALID_STATE, "Tidak ada sesi aktif")
        val elapsed = if (state.status == SessionStatus.RUNNING || state.status == SessionStatus.WARNING) {
            state.currentElapsedMs(now)
        } else state.accumulatedElapsedMs
        state = state.copy(
            status = SessionStatus.STOPPED,
            accumulatedElapsedMs = elapsed,
            lastResumedAtElapsedRealtimeMs = null,
            finalized = true,
            endReason = reason,
            revision = state.revision + 1L
        )
        return accepted()
    }

    private fun reset(): CommandResult {
        state = SessionState(unitId = state.unitId, revision = state.revision + 1L)
        return accepted()
    }

    private fun accepted(effects: List<SessionEffect> = emptyList()) = CommandResult.Accepted(state, effects)
    private fun reject(code: ErrorCode, message: String) = CommandResult.Rejected(code, message)
}
