package com.ribhlab.rivotalk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * In-app, entirely offline help for RivoTalk. Only real user operations are described.
 * No connection / signal is simulated and help does not request extra permissions.
 * Parent ModalBottomSheet provides vertical scrolling and screen insets.
 */
@Composable
fun RivoHelpSheet13() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.HelpOutline,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.help13_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            stringResource(R.string.help13_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        RivoHelpStep13(Icons.Rounded.Settings, R.string.help13_permissions_title, R.string.help13_permissions_body)
        RivoHelpStep13(Icons.Rounded.Radio, R.string.help13_host_title, R.string.help13_host_body)
        RivoHelpStep13(Icons.Rounded.Bluetooth, R.string.help13_join_title, R.string.help13_join_body)
        RivoHelpStep13(Icons.Rounded.CheckCircle, R.string.help13_verify_title, R.string.help13_verify_body)
        RivoHelpStep13(Icons.Rounded.Mic, R.string.help13_ptt_title, R.string.help13_ptt_body)
        RivoHelpStep13(Icons.Rounded.VolumeUp, R.string.help13_audio_title, R.string.help13_audio_body)
        RivoHelpStep13(Icons.Rounded.Wifi, R.string.help13_wifi_title, R.string.help13_wifi_body)
        RivoHelpStep13(Icons.Rounded.PhoneAndroid, R.string.help13_troubleshoot_title, R.string.help13_troubleshoot_body)
        RivoHelpStep13(Icons.Rounded.Security, R.string.help13_privacy_title, R.string.help13_privacy_body)
    }
}

@Composable
private fun RivoHelpStep13(icon: ImageVector, titleId: Int, bodyId: Int) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.padding(11.dp).size(22.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    stringResource(titleId),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(bodyId),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
