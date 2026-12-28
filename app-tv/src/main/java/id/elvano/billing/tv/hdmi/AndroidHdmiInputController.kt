package id.elvano.billing.tv.hdmi

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.content.pm.PackageManager

class AndroidHdmiInputController(private val context: Context) : HdmiInputController {
    override fun getAvailableHdmiInputs(): List<HdmiInputOption> {
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_LIVE_TV)) return emptyList()
        val manager = try {
            context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
        } catch (_: SecurityException) {
            null
        } ?: return emptyList()

        return try {
            manager.tvInputList.mapNotNull { info ->
                val passthrough = try { info.isPassthroughInput } catch (_: RuntimeException) { false }
                if (info.type != TvInputInfo.TYPE_HDMI && !passthrough) return@mapNotNull null
                val custom = try { info.loadCustomLabel(context)?.toString()?.takeIf(String::isNotBlank) } catch (_: RuntimeException) { null }
                val label = custom ?: try { info.loadLabel(context)?.toString() } catch (_: RuntimeException) { null } ?: info.id
                val connected = try {
                    manager.getInputState(info.id) == TvInputManager.INPUT_STATE_CONNECTED
                } catch (_: SecurityException) {
                    false
                } catch (_: RuntimeException) {
                    false
                }
                HdmiInputOption(info.id, label, custom, connected, passthrough)
            }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: RuntimeException) {
            emptyList()
        }
    }

    override fun switchToInput(inputId: String, fallbackLiveTvPackage: String?): HdmiSwitchResult {
        var tierOneFailure = true
        try {
            val uri = TvContract.buildChannelUriForPassthroughInput(inputId)
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return HdmiSwitchResult.Success("TIER_1_TIF", inputId)
            }
        } catch (_: ActivityNotFoundException) {
            tierOneFailure = true
        } catch (_: SecurityException) {
            tierOneFailure = true
        } catch (_: RuntimeException) {
            tierOneFailure = true
        }
        if (!fallbackLiveTvPackage.isNullOrBlank()) {
            try {
                val launch = context.packageManager.getLaunchIntentForPackage(fallbackLiveTvPackage)
                if (launch != null) {
                    context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return HdmiSwitchResult.Success("TIER_2_LIVE_TV", fallbackLiveTvPackage)
                }
            } catch (_: ActivityNotFoundException) {
                tierOneFailure = true
            } catch (_: SecurityException) {
                tierOneFailure = true
            } catch (_: RuntimeException) {
                tierOneFailure = true
            }
        }
        return HdmiSwitchResult.ManualRequired(
            "UNSUPPORTED_FIRMWARE",
            "Firmware tidak menyediakan perpindahan HDMI otomatis. Pilih input dengan remote TV/HDMI-CEC atau atur package fallback Live TV yang sesuai."
        )
    }
}
