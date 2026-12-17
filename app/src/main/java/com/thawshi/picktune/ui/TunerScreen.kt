package com.thawshi.picktune.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thawshi.picktune.music.GuitarTunings
import com.thawshi.picktune.music.TuningPreset
import com.thawshi.picktune.music.TuningStatus
import com.thawshi.picktune.ui.components.GuitarHeadstock
import com.thawshi.picktune.ui.components.TuningMeter
import com.thawshi.picktune.ui.theme.TunerColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TunerScreen(viewModel: TunerViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showPresetSheet by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionChanged(granted)
    }

    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionChanged(hasPermission)
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(lifecycleOwner, uiState.hasMicPermission) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.onPermissionChanged(granted)
                    if (granted) {
                        viewModel.onScreenStarted()
                    }
                }
                Lifecycle.Event.ON_STOP -> viewModel.onScreenStopped()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = TunerColors.Background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            TunerGridBackdrop(modifier = Modifier.fillMaxSize())

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                TopBrandHeader(
                    showAutoToggle = !uiState.selectedPreset.isChromatic,
                    isAutoMode = uiState.isAutoMode,
                    onToggleAuto = { viewModel.toggleAutoMode() }
                )

                SubHeaderRow(
                    selectedPreset = uiState.selectedPreset,
                    onOpenPresets = { showPresetSheet = true }
                )

                if (!uiState.hasMicPermission) {
                    MicrophonePermissionCard(
                        onRequestPermission = {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onOpenSettings = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                            context.startActivity(intent)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 20.dp)
                    )
                } else {
                    val targetIdx = if (!uiState.isAutoMode) uiState.lockedStringIndex else uiState.playingStringIndex
                    val targetStringLabel = targetIdx?.let {
                        uiState.selectedPreset.strings.getOrNull(it)?.noteName
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    TuningMeter(
                        detectedPitch = uiState.detectedPitch,
                        isSignalActive = uiState.isSignalActive,
                        verticalTrail = uiState.verticalTrail,
                        inTuneProgress = uiState.inTuneProgress,
                        isInTuneConfirmed = uiState.isInTuneConfirmed,
                        targetStringLabel = targetStringLabel,
                        isPlayingReference = uiState.playingStringIndex != null
                    )

                    if (uiState.errorMessage != null) {
                        Text(
                            text = uiState.errorMessage ?: "",
                            color = TunerColors.OffRed,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    if (!uiState.selectedPreset.isChromatic) {
                        GuitarHeadstock(
                            strings = uiState.selectedPreset.strings,
                            isAutoMode = uiState.isAutoMode,
                            lockedStringIndex = uiState.lockedStringIndex,
                            matchedStringIndex = uiState.detectedPitch?.matchedStringIndex,
                            isMatchedInTune = uiState.isInTuneConfirmed &&
                                uiState.detectedPitch?.status == TuningStatus.IN_TUNE &&
                                uiState.isSignalActive,
                            matchedStatus = if (uiState.isSignalActive) uiState.detectedPitch?.status else null,
                            playingStringIndex = uiState.playingStringIndex,
                            tunedStringIndices = uiState.tunedStringIndices,
                            onSelectString = { viewModel.selectString(it) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ChromaticModeBanner()
                        }
                    }
                }
            }
        }
    }

    if (showPresetSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPresetSheet = false },
            sheetState = sheetState,
            containerColor = TunerColors.Surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Select Tuning",
                    color = TunerColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(GuitarTunings.presets, key = { it.id }) { preset ->
                        val isSelected = preset.id == uiState.selectedPreset.id
                        PresetListItem(
                            preset = preset,
                            isSelected = isSelected,
                            onClick = {
                                viewModel.selectPreset(preset)
                                showPresetSheet = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TunerGridBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val gridSpacing = 28.dp.toPx()
        val w = size.width
        val h = size.height
        val gridBottom = h * 0.65f

        var x = 0f
        while (x <= w) {
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        TunerColors.GridLine.copy(alpha = 0.7f),
                        TunerColors.GridLine.copy(alpha = 0.45f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = gridBottom
                ),
                start = Offset(x, 0f),
                end = Offset(x, gridBottom),
                strokeWidth = 1.dp.toPx()
            )
            x += gridSpacing
        }

        var y = 0f
        while (y <= gridBottom) {
            val fade = (1f - (y / gridBottom)).coerceIn(0f, 1f)
            drawLine(
                color = TunerColors.GridLine.copy(alpha = 0.65f * fade),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx()
            )
            y += gridSpacing
        }

        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    TunerColors.CenterLine,
                    TunerColors.CenterLine,
                    Color.Transparent
                ),
                startY = 0f,
                endY = h * 0.56f
            ),
            start = Offset(w / 2f, 0f),
            end = Offset(w / 2f, h * 0.56f),
            strokeWidth = 1.2.dp.toPx()
        )
    }
}

@Composable
private fun TopBrandHeader(
    showAutoToggle: Boolean,
    isAutoMode: Boolean,
    onToggleAuto: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = TunerColors.TextPrimary, fontWeight = FontWeight.ExtraBold)) {
                    append("pick")
                }
                withStyle(SpanStyle(color = TunerColors.BrandOrange, fontWeight = FontWeight.ExtraBold)) {
                    append("tune")
                }
            },
            fontSize = 28.sp,
            letterSpacing = (-0.8).sp
        )

        if (showAutoToggle) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "AUTO",
                    color = TunerColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = isAutoMode,
                    onCheckedChange = { onToggleAuto() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = TunerColors.BrandOrange,
                        uncheckedThumbColor = TunerColors.TextSecondary,
                        uncheckedTrackColor = TunerColors.SurfaceVariant,
                        uncheckedBorderColor = TunerColors.BorderSubtle
                    )
                )
            }
        }
    }
}

@Composable
private fun SubHeaderRow(
    selectedPreset: TuningPreset,
    onOpenPresets: () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 18.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onOpenPresets)
            .padding(vertical = 2.dp, horizontal = 2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (selectedPreset.isChromatic) "Chromatic" else "Guitar 6-string",
                color = TunerColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Choose tuning",
                tint = TunerColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = selectedPreset.name,
            color = TunerColors.TextSecondary,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun MicrophonePermissionCard(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(TunerColors.Surface)
                .border(1.dp, TunerColors.BorderSubtle, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(TunerColors.BrandOrange.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = TunerColors.BrandOrange,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Microphone Access Needed",
                color = TunerColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "PickTune listens locally on your device to detect string pitch in real time. Audio is never recorded or uploaded.",
                color = TunerColors.TextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TunerColors.BrandOrange,
                    contentColor = Color(0xFF231404)
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Allow Microphone",
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenSettings) {
                Text(
                    text = "Open App Settings",
                    color = TunerColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ChromaticModeBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(TunerColors.Surface)
            .border(1.dp, TunerColors.BorderSubtle, RoundedCornerShape(18.dp))
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = TunerColors.BrandOrange,
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(
                text = "Chromatic Mode Active",
                color = TunerColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Detects any 12-tone note across all octaves for capo or custom tunings.",
                color = TunerColors.TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun PresetListItem(
    preset: TuningPreset,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isSelected) TunerColors.BrandOrange.copy(alpha = 0.14f)
                else TunerColors.SurfaceVariant
            )
            .border(
                width = 1.dp,
                color = if (isSelected) TunerColors.BrandOrange else TunerColors.BorderSubtle,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = preset.name,
                color = TunerColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = preset.subtitle,
                color = TunerColors.TextSecondary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = TunerColors.BrandOrange
            )
        }
    }
}
