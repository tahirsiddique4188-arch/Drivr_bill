package com.drivebill.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivebill.app.R
import com.drivebill.app.ui.components.ClayButton
import com.drivebill.app.ui.components.ClayCard
import com.drivebill.app.ui.theme.ClayCanvas
import com.drivebill.app.ui.theme.ClayCyanDark
import com.drivebill.app.ui.theme.ClayInk
import com.drivebill.app.ui.theme.ClayMintDark
import com.drivebill.app.ui.theme.ClayMuted
import com.drivebill.app.ui.theme.ClayRoseDark

@Composable
fun LoginScreen(
    onGoogleSignIn: () -> Unit,
    onContinueOffline: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ClayCanvas)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_drivebill_logo),
            contentDescription = "DriveBill Logo",
            modifier = Modifier
                .size(96.dp)
                .shadow(14.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
        )
        Spacer(Modifier.height(16.dp))
        Text("DriveBill", color = ClayInk, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Smart GST & Normal Billing powered by your own Google Drive",
            color = ClayMuted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(24.dp))
        ClayCard {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                BulletRow(Icons.Rounded.CloudDone, ClayCyanDark, "Auto Google Drive Sync", "Creates DriveBill_Drive/ automatically for seamless phone & PC access.")
                BulletRow(Icons.Rounded.NotificationsActive, ClayMintDark, "Live UPI Listener + Auto WhatsApp", "Detects UPI payments instantly & sends PDF bills to customer WhatsApp.")
                BulletRow(Icons.Rounded.DeleteSweep, ClayRoseDark, "Direct Drive Cleaner", "Clean old PDFs, pictures, or reset all Drive data directly from the app.")
            }
        }

        Spacer(Modifier.height(24.dp))
        ClayButton(
            text = "Sign in with Google Drive",
            icon = Icons.Rounded.AccountCircle,
            modifier = Modifier.fillMaxWidth(),
            onClick = onGoogleSignIn
        )
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onContinueOffline,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Continue in Local Mode", color = ClayMuted, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BulletRow(icon: ImageVector, tint: Color, title: String, desc: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = ClayInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Text(desc, color = ClayMuted, fontSize = 11.5.sp, lineHeight = 16.sp)
        }
    }
}
