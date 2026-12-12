package com.duskwall.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.duskwall.app.domain.model.AppSetupStatus
import com.duskwall.app.util.AppSetupHelper

@Composable
fun AppSetupReliabilitySection(
    status: AppSetupStatus,
    onConfigureNotifications: () -> Unit,
    onConfigureBattery: () -> Unit,
    onConfigureAutoRevoke: () -> Unit,
    onOpenLockScreenSettings: () -> Unit,
    onToggleLockCarouselDone: (Boolean) -> Unit,
    onReopenSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedKey by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "App Setup & Reliability",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (status.allDone) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Text(
                            text = status.summaryLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (status.allDone) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                TextButton(
                    onClick = onReopenSetup,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Re-open Setup")
                }
            }

            HorizontalDivider()

            SetupChecklistRow(
                icon = Icons.Rounded.Notifications,
                title = "Notifications",
                isDone = status.notificationsEnabled,
                recommendedState = "Recommended: ON",
                explanation = "Allow notifications to see wallpaper sync alerts.",
                expanded = expandedKey == "notif",
                onToggleExpand = {
                    expandedKey = if (expandedKey == "notif") null else "notif"
                },
                actionContent = {
                    FilledTonalButton(
                        onClick = onConfigureNotifications,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = if (status.notificationsEnabled) "Settings" else "Configure",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            )

            HorizontalDivider()

            SetupChecklistRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Battery Optimization",
                isDone = status.unrestrictedBatteryEnabled,
                recommendedState = "Recommended: Unrestricted",
                explanation = "Set Battery to Unrestricted so theme changes run on time.",
                expanded = expandedKey == "battery",
                onToggleExpand = {
                    expandedKey = if (expandedKey == "battery") null else "battery"
                },
                actionContent = {
                    FilledTonalButton(
                        onClick = onConfigureBattery,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = if (status.unrestrictedBatteryEnabled) "Settings" else "Configure",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            )

            HorizontalDivider()

            SetupChecklistRow(
                icon = Icons.Rounded.Shield,
                title = "Pause Activity If Unused",
                isDone = status.autoRevokeExempt,
                recommendedState = "Recommended: OFF",
                explanation = if (status.autoRevokeSupported) {
                    "Turn off 'Pause app activity if unused' in App Info to keep permissions active."
                } else {
                    "Not required on this Android version; permissions remain active."
                },
                expanded = expandedKey == "autorevoke",
                onToggleExpand = {
                    expandedKey = if (expandedKey == "autorevoke") null else "autorevoke"
                },
                actionContent = {
                    FilledTonalButton(
                        onClick = onConfigureAutoRevoke,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text(
                            text = if (status.autoRevokeExempt) "App Info" else "Configure",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            )

            HorizontalDivider()

            SetupChecklistRow(
                icon = Icons.Rounded.Lock,
                title = "Lock Screen Carousel",
                isDone = status.lockScreenCarouselReviewed,
                recommendedState = "Recommended: OFF",
                explanation = AppSetupHelper.oemLockCarouselHint(),
                expanded = expandedKey == "carousel",
                onToggleExpand = {
                    expandedKey = if (expandedKey == "carousel") null else "carousel"
                },
                actionContent = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onOpenLockScreenSettings,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Display", style = MaterialTheme.typography.labelMedium)
                        }
                        FilterChip(
                            selected = status.lockScreenCarouselReviewed,
                            onClick = { onToggleLockCarouselDone(!status.lockScreenCarouselReviewed) },
                            label = {
                                Text(
                                    text = if (status.lockScreenCarouselReviewed) "Done" else "Mark Done",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            leadingIcon = if (status.lockScreenCarouselReviewed) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(32.dp)
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun SetupChecklistRow(
    icon: ImageVector,
    title: String,
    isDone: Boolean,
    recommendedState: String,
    explanation: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    actionContent: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isDone) "Done" else "Not Done",
                    tint = if (isDone) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (isDone) "Done • $recommendedState" else "Not Done • $recommendedState",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDone) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse details" else "Expand details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 26.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                actionContent()
            }
        }

        if (!expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 26.dp),
                horizontalArrangement = Arrangement.Start
            ) {
                actionContent()
            }
        }
    }
}
