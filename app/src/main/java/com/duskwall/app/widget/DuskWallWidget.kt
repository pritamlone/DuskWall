package com.duskwall.app.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.duskwall.app.DuskWallApplication
import com.duskwall.app.MainActivity
import com.duskwall.app.domain.model.ThemeMode

class DuskWallWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as DuskWallApplication
        val container = app.container
        val activeMode = container.themeDetectionManager.currentThemeMode(context.resources.configuration)
        val prefs = container.preferencesRepository.getSnapshot()
        val staticSlot = prefs.slotFor(activeMode)
        val videoSlot = prefs.videoSlotFor(activeMode)
        val isLiveActive = container.wallpaperRepository.isSystemLiveWallpaperActive()

        provideContent {
            GlanceTheme {
                WidgetContent(
                    activeMode = activeMode,
                    isFolderMode = if (isLiveActive) {
                        videoSlot.isFolderMode || staticSlot.isFolderMode
                    } else {
                        staticSlot.isFolderMode
                    },
                    isConfigured = staticSlot.isConfigured || videoSlot.isConfigured
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(
        activeMode: ThemeMode,
        isFolderMode: Boolean,
        isConfigured: Boolean
    ) {
        val modeLabel = if (activeMode == ThemeMode.DARK) "Dark Mode" else "Light Mode"
        val actionLabel = when {
            isFolderMode -> "Shuffle"
            isConfigured -> "Sync"
            else -> "Setup"
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(22.dp)
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "DuskWall",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = modeLabel,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    )
                }

                Text(
                    text = actionLabel,
                    modifier = GlanceModifier
                        .background(GlanceTheme.colors.primaryContainer)
                        .cornerRadius(14.dp)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .clickable(
                            if (isConfigured) {
                                actionRunCallback<SyncWidgetAction>()
                            } else {
                                actionStartActivity<MainActivity>()
                            }
                        ),
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimaryContainer,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}

class SyncWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val app = context.applicationContext as? DuskWallApplication ?: return
        val container = app.container
        container.wallpaperRepository.syncFromSystemSurface(shuffleFolder = true)
        container.notifySystemSurfacesUpdated()
    }
}

class DuskWallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DuskWallWidget()
}
