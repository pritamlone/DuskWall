package com.duskwall.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.duskwall.app.domain.model.AppSetupStatus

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
    var expanded by rememberSaveable(status.allDone) {
        mutableStateOf(!status.allDone)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = tween(160))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "App Setup",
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
                            style = MaterialTheme.typography.labelSmall,
                            color = if (status.allDone) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse setup" else "Expand setup",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(150)) + expandVertically(tween(160)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(140))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider()

                    CompactSetupRow(
                        title = "Notifications",
                        statusText = if (status.notificationsEnabled) "Enabled" else "Off",
                        isDone = status.notificationsEnabled,
                        actionLabel = if (status.notificationsEnabled) "Manage" else "Allow",
                        onAction = onConfigureNotifications
                    )

                    HorizontalDivider()

                    CompactSetupRow(
                        title = "Battery Usage",
                        statusText = if (status.unrestrictedBatteryEnabled) "Unrestricted" else "Restricted",
                        isDone = status.unrestrictedBatteryEnabled,
                        actionLabel = if (status.unrestrictedBatteryEnabled) "Manage" else "Allow",
                        onAction = onConfigureBattery
                    )
                    if (!status.unrestrictedBatteryEnabled) {
                        Text(
                            text = com.duskwall.app.util.AppSetupHelper.oemBatteryOptimizationHint(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 30.dp, end = 4.dp)
                        )
                    }

                    HorizontalDivider()

                    CompactSetupRow(
                        title = "Unused App Pause",
                        statusText = if (status.autoRevokeExempt) "Disabled" else "Active",
                        isDone = status.autoRevokeExempt,
                        actionLabel = if (status.autoRevokeExempt) "App Info" else "Disable",
                        onAction = onConfigureAutoRevoke
                    )

                    HorizontalDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenLockScreenSettings),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusCheckIcon(isDone = status.lockScreenCarouselReviewed)
                            Column {
                                Text(
                                    text = "Lock Screen Carousel",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (status.lockScreenCarouselReviewed) {
                                        "Reviewed • Tap to open Display"
                                    } else {
                                        "Tap to turn off in Display"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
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
                            } else null,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 36.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onReopenSetup,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Open Setup Guide", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSetupRow(
    title: String,
    statusText: String,
    isDone: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusCheckIcon(isDone = isDone)
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDone) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        FilledTonalButton(
            onClick = onAction,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.heightIn(min = 36.dp)
        ) {
            Text(text = actionLabel, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun StatusCheckIcon(isDone: Boolean) {
    Icon(
        imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
        contentDescription = if (isDone) "Done" else "Pending",
        tint = if (isDone) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.size(18.dp)
    )
}
