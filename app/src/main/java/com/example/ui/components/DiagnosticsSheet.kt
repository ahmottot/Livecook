package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MockProviderStatus
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HudGlassBorder
import com.example.ui.theme.OnCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsBottomSheet(
    mockProviderStatus: MockProviderStatus,
    hasOverlayPermission: Boolean,
    hasLocationPermission: Boolean,
    hasNotificationPermission: Boolean,
    onDismiss: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isMockActive = mockProviderStatus == MockProviderStatus.ACTIVE

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.diagnostics_title),
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
            Text(
                text = "GeoShift 3D injects coordinates directly on-device via Android Mock Location without needing a PC.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            DiagnosticCheckRow(
                icon = Icons.Default.DeveloperMode,
                title = "Mock Location App",
                subtitle = if (isMockActive) {
                    "GeoShift 3D is active in Developer Options."
                } else {
                    "Enable Developer Options → Select mock location app → GeoShift 3D. In-app preview remains active meanwhile."
                },
                isReady = isMockActive,
                actionLabel = if (isMockActive) "Options" else "Open Dev Settings",
                onAction = onOpenDeveloperOptions,
                testTag = "diag_mock_location_button"
            )

            DiagnosticCheckRow(
                icon = Icons.Default.Layers,
                title = "Floating Joystick Overlay",
                subtitle = if (hasOverlayPermission) {
                    "Display over other apps is granted."
                } else {
                    "Allow Display over other apps to move your GPS while using maps or other apps."
                },
                isReady = hasOverlayPermission,
                actionLabel = if (hasOverlayPermission) "Manage" else "Grant Overlay",
                onAction = onOpenOverlaySettings,
                testTag = "diag_overlay_button"
            )

            DiagnosticCheckRow(
                icon = Icons.Default.LocationOn,
                title = "Location Provider Access",
                subtitle = if (hasLocationPermission) {
                    "Fused & GPS provider mock injection enabled."
                } else {
                    "Grant Location permission so FusedLocationProvider accepts simulated coordinates."
                },
                isReady = hasLocationPermission,
                actionLabel = if (hasLocationPermission) "Granted" else "Allow",
                actionEnabled = !hasLocationPermission,
                onAction = onRequestLocationPermission,
                testTag = "diag_location_button"
            )

            DiagnosticCheckRow(
                icon = Icons.Default.Notifications,
                title = "Simulation Status Notification",
                subtitle = if (hasNotificationPermission) {
                    "Background route & pause controls visible in status shade."
                } else {
                    "Recommended for quick Pause / Stop controls while simulating."
                },
                isReady = hasNotificationPermission,
                actionLabel = if (hasNotificationPermission) "Granted" else "Allow",
                actionEnabled = !hasNotificationPermission,
                onAction = onRequestNotificationPermission,
                testTag = "diag_notification_button"
            )
        }
    }
}

@Composable
private fun DiagnosticCheckRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isReady: Boolean,
    actionLabel: String,
    actionEnabled: Boolean = true,
    onAction: () -> Unit,
    testTag: String
) {
    Surface(
        color = SlateSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (isReady) SignalEmerald.copy(alpha = 0.4f) else HudGlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isReady) SignalEmerald else TacticalAmber,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Icon(
                        imageVector = if (isReady) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                        contentDescription = if (isReady) "Ready" else "Action needed",
                        tint = if (isReady) SignalEmerald else TacticalAmber,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            OutlinedButton(
                onClick = onAction,
                enabled = actionEnabled,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (actionEnabled) ElectricCyan else HudGlassBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (actionEnabled) ElectricCyan else SignalEmerald
                )
            }
        }
    }
}

@Composable
fun OverlayRationaleDialog(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = {
            Text("Enable Floating Joystick", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        },
        text = {
            Text(
                text = "Allow GeoShift 3D to display over other apps so you can steer your simulated GPS position with the floating analog joystick while viewing any map or app.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = OnCyan),
                modifier = Modifier.testTag("confirm_overlay_settings_button")
            ) {
                Text("Open Overlay Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Not Now", color = TextSecondary)
            }
        }
    )
}
