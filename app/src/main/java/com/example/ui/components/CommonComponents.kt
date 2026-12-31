package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SyncStatus
import com.example.data.ThemeMode
import com.example.model.DeliveryOrder
import com.example.model.Formatters
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle

@Composable
fun SyncStatusBanner(
    syncStatus: SyncStatus,
    modifier: Modifier = Modifier
) {
    if (!syncStatus.shouldShowBanner) return
    val semanticColors = LocalShiftPulseColors.current

    val isErrorState = syncStatus.lastError != null
    val isOfflineState = !syncStatus.isOnline
    val bgColor = when {
        isErrorState -> MaterialTheme.colorScheme.errorContainer
        isOfflineState -> semanticColors.cardElevated
        else -> semanticColors.peachSoft
    }
    val contentColor = when {
        isErrorState -> MaterialTheme.colorScheme.onErrorContainer
        isOfflineState -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.primary
    }
    val icon = when {
        isOfflineState -> Icons.Rounded.WifiOff
        syncStatus.isUploading -> Icons.Rounded.CloudUpload
        else -> Icons.Rounded.CloudOff
    }
    val label = when {
        isOfflineState && syncStatus.isUploading -> {
            val countText = if (syncStatus.activeUploads > 0) " (${syncStatus.activeUploads})" else ""
            "Offline • Saved on phone, waiting to upload$countText"
        }
        isOfflineState -> "Offline • Showing saved data"
        syncStatus.isSlowUpload -> {
            val countText = if (syncStatus.activeUploads > 0) " (${syncStatus.activeUploads})" else ""
            "Slow internet • Uploading data$countText..."
        }
        syncStatus.isUploading -> "Uploading changes to cloud..."
        syncStatus.lastError != null -> "Sync warning: ${syncStatus.lastError}"
        else -> "Slow internet • Showing cached data"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(bgColor)
            .testTag("sync_status_banner")
    ) {
        if (syncStatus.isUploading && syncStatus.isOnline) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StaticProgressBar(
    progress: Float,
    color: Color,
    trackColor: Color,
    height: Dp = 6.dp,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(trackColor, RoundedCornerShape(height / 2))
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .background(color, RoundedCornerShape(height / 2))
            )
        }
    }
}

@Composable
fun FoodiSectionDivider(modifier: Modifier = Modifier) {
    val semanticColors = LocalShiftPulseColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(semanticColors.sectionBand)
    )
}

@Composable
fun PlatformBadge(
    platform: String,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val badgeColor = when {
        platform.contains("Foodi", ignoreCase = true) -> MaterialTheme.colorScheme.primary
        platform.contains("Foodpanda", ignoreCase = true) -> Color(0xFFD70F64)
        platform.contains("Pathao", ignoreCase = true) -> semanticColors.tipGold
        platform.contains("Shohoz", ignoreCase = true) -> semanticColors.basePay
        else -> semanticColors.infoBlue
    }
    val badgeBg = if (platform.contains("Foodi", ignoreCase = true)) {
        semanticColors.peachSoft
    } else {
        badgeColor.copy(alpha = 0.12f)
    }

    Surface(
        color = badgeBg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = platform,
            style = MaterialTheme.typography.labelSmall,
            color = badgeColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    accentColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitle: String? = null,
    containerColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    Surface(
        color = containerColor ?: semanticColors.cardElevated,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
            Text(
                text = value,
                style = TabularMetricStyle,
                color = accentColor,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun OrderRowCard(
    order: DeliveryOrder,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    isLatest: Boolean = false,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semanticColors.subtleBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 11.dp, bottom = 11.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(semanticColors.emeraldSoft, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = semanticColors.basePay,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = order.merchantName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLatest) {
                        Surface(
                            color = semanticColors.peachSoft,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "Latest",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    } else if (!order.platform.equals("Foodi", ignoreCase = true)) {
                        PlatformBadge(platform = order.platform)
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Delivered at ${Formatters.formatTimePadded(order.completedAtMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Fare ${Formatters.formatTk(order.basePayCents)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (order.tipCents > 0L) {
                        Text(
                            text = "Tip ${Formatters.formatTk(order.tipCents)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.formatTk(order.totalCents),
                    style = TabularSmallStyle,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("edit_order_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("delete_order_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyShiftCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = semanticColors.cardElevated),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, semanticColors.subtleBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(semanticColors.peachSoft, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Inbox,
                    contentDescription = stringResource(R.string.cd_empty_state),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onAction,
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_state_action_button")
                ) {
                    Text(text = actionLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AccountSyncDialog(
    userEmail: String?,
    displayName: String?,
    themeMode: ThemeMode,
    syncStatus: SyncStatus? = null,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = semanticColors.peachSoft,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp)
                    )
                }
                Text(
                    text = "Rider Account & Theme",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!displayName.isNullOrBlank()) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = userEmail ?: "Signed in with Google",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "App Appearance",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val icon = when (mode) {
                            ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                            ThemeMode.DARK -> Icons.Rounded.DarkMode
                        }
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSelectThemeMode(mode) },
                            leadingIcon = {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(mode.label, maxLines = 1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                val syncBg = when {
                    syncStatus == null || (!syncStatus.shouldShowBanner) -> semanticColors.emeraldSoft
                    !syncStatus.isOnline -> semanticColors.cardElevated
                    else -> semanticColors.peachSoft
                }
                val syncTint = when {
                    syncStatus == null || (!syncStatus.shouldShowBanner) -> semanticColors.basePay
                    !syncStatus.isOnline -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.primary
                }
                val syncIcon = when {
                    syncStatus == null -> Icons.Rounded.CloudDone
                    !syncStatus.isOnline -> Icons.Rounded.WifiOff
                    syncStatus.isUploading -> Icons.Rounded.CloudUpload
                    syncStatus.isFromCache -> Icons.Rounded.CloudOff
                    else -> Icons.Rounded.CloudDone
                }
                val syncLabel = when {
                    syncStatus == null -> "Real-time Firestore sync active across your devices."
                    !syncStatus.isOnline && syncStatus.isUploading -> "Offline. Changes are queued locally and will upload when internet returns."
                    !syncStatus.isOnline -> "Offline. Showing cached data saved on this phone."
                    syncStatus.isSlowUpload -> "Slow internet detected. Uploading queued changes..."
                    syncStatus.isUploading -> "Uploading your latest changes to the cloud..."
                    syncStatus.isFromCache -> "Slow internet. Showing cached data until server responds."
                    else -> "Real-time Firestore sync active across your devices."
                }
                Surface(
                    color = syncBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = syncIcon,
                            contentDescription = null,
                            tint = syncTint
                        )
                        Text(
                            text = syncLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.sign_out))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
