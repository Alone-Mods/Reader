package com.readerv1.app.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.readerv1.app.BuildConfig
import com.readerv1.app.core.designsystem.GlassConfig
import com.readerv1.app.core.designsystem.ImageQuality
import com.readerv1.app.core.designsystem.LocalThemePalette
import com.readerv1.app.core.designsystem.ReaderColors
import com.readerv1.app.core.designsystem.ThemePreset
import com.readerv1.app.core.designsystem.liquidGlass
import com.readerv1.app.core.update.AppReleaseInfo
import com.readerv1.app.core.update.AppUpdateChecker
import com.readerv1.app.core.update.UpdateCheckResult
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    glassConfig: GlassConfig,
    onGlassConfigChange: (GlassConfig) -> Unit,
    onUpdateAvailable: (AppReleaseInfo) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalThemePalette.current
    val scope = rememberCoroutineScope()

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf("v${BuildConfig.VERSION_NAME} • Alone-Mods/Reader") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .liquidGlass(shape = RoundedCornerShape(50), glowElevation = 4.dp)
                        .clickable(onClick = onBack)
                        .padding(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = ReaderColors.GlowWhite,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column {
                    Text(
                        text = "Appearance & System",
                        color = ReaderColors.GlowWhite,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Theme Palettes, Liquid Glass & Updates",
                        color = ReaderColors.MutedWhite,
                        fontSize = 12.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Kotatsu-style Color Palette Picker
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(18.dp), glowElevation = 6.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Color Palette",
                    color = ReaderColors.GlowWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ThemePreset.entries.forEach { preset ->
                        val selected = glassConfig.themePreset == preset
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) Color.White.copy(alpha = 0.08f) else Color.Transparent
                                )
                                .clickable {
                                    onGlassConfigChange(glassConfig.copy(themePreset = preset))
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(preset.accentColor)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Text(
                                text = preset.displayName,
                                color = if (selected) ReaderColors.GlowWhite else ReaderColors.MutedWhite,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSwitchCard(
                title = "AMOLED Pitch Black",
                subtitle = "Pure #000000 void background (off = soft dark slate)",
                checked = glassConfig.amoledBlack,
                onCheckedChange = { onGlassConfigChange(glassConfig.copy(amoledBlack = it)) },
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(18.dp), glowElevation = 4.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Reading Image Quality",
                    color = ReaderColors.GlowWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Controls resolution, color depth & MangaDex data-saver mode",
                    color = ReaderColors.MutedWhite,
                    fontSize = 11.sp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ImageQuality.entries.forEach { q ->
                        val selected = glassConfig.imageQuality == q
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) palette.accent else Color.White.copy(alpha = 0.08f)
                                )
                                .clickable {
                                    onGlassConfigChange(glassConfig.copy(imageQuality = q))
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = q.displayName,
                                color = if (selected) palette.onAccent else ReaderColors.SoftWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(18.dp), glowElevation = 6.dp)
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Liquid Glass Blur Intensity",
                        color = ReaderColors.GlowWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${(glassConfig.intensity * 100).toInt()}%",
                        color = ReaderColors.SoftWhite,
                        fontSize = 13.sp,
                    )
                }
                Slider(
                    value = glassConfig.intensity,
                    onValueChange = { onGlassConfigChange(glassConfig.copy(intensity = it)) },
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = ReaderColors.HairlineBorder,
                    ),
                )
            }
        }

        item {
            SettingsSwitchCard(
                title = "Ambient Specular Glow",
                subtitle = "Soft accent edge highlight on floating glass pills",
                checked = glassConfig.glowEnabled,
                onCheckedChange = { onGlassConfigChange(glassConfig.copy(glowEnabled = it)) },
            )
        }

        item {
            SettingsSwitchCard(
                title = "ORV System Blue Errors",
                subtitle = "Use holographic blue for [System] error dialogs (off = monochrome glass)",
                checked = glassConfig.useOrvBlueSystemDialogs,
                onCheckedChange = { onGlassConfigChange(glassConfig.copy(useOrvBlueSystemDialogs = it)) },
            )
        }

        // GitHub Release Auto-Update Card (Alone-Mods/Reader)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = RoundedCornerShape(18.dp), glowElevation = 6.dp)
                    .clickable(enabled = !isCheckingUpdate) {
                        scope.launch {
                            isCheckingUpdate = true
                            updateStatusText = "Checking GitHub releases..."
                            when (val res = AppUpdateChecker.checkForUpdate()) {
                                is UpdateCheckResult.Available -> {
                                    updateStatusText = "Update ${res.release.versionTag} available!"
                                    onUpdateAvailable(res.release)
                                }
                                is UpdateCheckResult.UpToDate -> {
                                    updateStatusText = "Up to date (v${BuildConfig.VERSION_NAME})"
                                }
                                is UpdateCheckResult.Error -> {
                                    updateStatusText = res.message
                                }
                            }
                            isCheckingUpdate = false
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Check for App Updates",
                        color = ReaderColors.GlowWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = updateStatusText,
                        color = ReaderColors.MutedWhite,
                        fontSize = 12.sp,
                    )
                }
                if (isCheckingUpdate) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Text(
                        text = "Repo",
                        color = palette.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Alone-Mods/Reader/releases"))
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalThemePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(18.dp), glowElevation = 4.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = ReaderColors.GlowWhite,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = ReaderColors.MutedWhite,
                fontSize = 12.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = ReaderColors.SoftWhite,
                uncheckedTrackColor = ReaderColors.ObsidianSurface,
            ),
        )
    }
}
