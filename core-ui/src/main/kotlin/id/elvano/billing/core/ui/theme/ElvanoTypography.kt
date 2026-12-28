package id.elvano.billing.core.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object ElvanoTypography {
    val DisplayTimer = TextStyle(fontSize = 104.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    val LargeAmount = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    val MediumAmount = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    val Body = TextStyle(fontSize = 16.sp)
    val Label = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
}
