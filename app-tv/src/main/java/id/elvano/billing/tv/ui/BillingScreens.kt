package id.elvano.billing.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.tv.material3.Text
import id.elvano.billing.core.ui.theme.ElvanoColors

@Composable
fun BillingScreens() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Layar billing TV dikelola oleh TvBillingRootScreen.", color = ElvanoColors.TextPrimary)
    }
}
