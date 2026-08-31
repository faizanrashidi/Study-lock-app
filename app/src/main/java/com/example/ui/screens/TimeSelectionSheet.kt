package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.StrictWarningBanner
import com.example.ui.components.tr
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.FocusPrimary
import com.example.ui.theme.StrictLockAmber
import com.example.ui.theme.StrictLockRed
import com.example.ui.theme.SuccessEmerald

data class PresetOption(
    val minutes: Int,
    val titleEn: String,
    val titleHi: String,
    val subtitleEn: String,
    val subtitleHi: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeSelectionSheet(
    language: String,
    initialStudyInterval: Int = 30,
    initialBreakInterval: Int = 10,
    onDismiss: () -> Unit,
    onConfirmTime: (durationMinutes: Int, studyIntervalMin: Int, breakIntervalMin: Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val presets = remember {
        listOf(
            PresetOption(20, "20 Min", "20 मिनट", "Quick Sprint", "त्वरित स्प्रिंट"),
            PresetOption(30, "30 Min", "30 मिनट", "Single Cycle", "एकल चक्र"),
            PresetOption(60, "1 Hour", "1 घंटा", "Standard Study", "मानक अध्ययन"),
            PresetOption(120, "2 Hours", "2 घंटे", "Deep Focus", "गहन फोकस"),
            PresetOption(180, "3 Hours", "3 घंटे", "Power Block", "पॉवर ब्लॉक"),
            PresetOption(240, "4 Hours", "4 घंटे", "Marathon Session", "मैराथन सत्र"),
            PresetOption(300, "5 Hours", "5 घंटे", "Mastery Session", "महा अभ्यास")
        )
    }

    var selectedMinutes by remember { mutableIntStateOf(60) }
    var isCustomSelected by remember { mutableStateOf(false) }
    var customSliderValue by remember { mutableIntStateOf(90) }

    var studyInterval by remember { mutableIntStateOf(initialStudyInterval) }
    var breakInterval by remember { mutableIntStateOf(initialBreakInterval) }

    val currentTotalMinutes = if (isCustomSelected) customSliderValue else selectedMinutes

    val cyclePeriod = (studyInterval + breakInterval).coerceAtLeast(1)
    val estimatedCycles = (currentTotalMinutes / cyclePeriod).coerceAtLeast(1)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = tr("Select Study Duration", "अध्ययन समय चुनें", language),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Presets Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            ) {
                items(presets) { preset ->
                    val isSelected = !isCustomSelected && selectedMinutes == preset.minutes
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                isCustomSelected = false
                                selectedMinutes = preset.minutes
                            }
                            .testTag("preset_${preset.minutes}_card"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                        border = if (isSelected) {
                            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                        } else null
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr(preset.titleEn, preset.titleHi, language),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tr(preset.subtitleEn, preset.subtitleHi, language),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Custom Time Option
                item {
                    val isSelected = isCustomSelected
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                isCustomSelected = true
                                selectedMinutes = customSliderValue
                            }
                            .testTag("custom_time_card"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                        border = if (isSelected) {
                            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                        } else null
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr("Custom", "कस्टम", language),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isSelected) "$customSliderValue min" else tr("Set any min", "मनचाहा समय", language),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Custom Slider Area if custom selected
            if (isCustomSelected) {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${customSliderValue / 60}h ${customSliderValue % 60}m ($customSliderValue ${tr("Minutes", "मिनट", language)})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Slider(
                            value = customSliderValue.toFloat(),
                            onValueChange = {
                                customSliderValue = (it.toInt() / 5) * 5 // step 5 min
                                selectedMinutes = customSliderValue
                            },
                            valueRange = 10f..480f,
                            steps = 93,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("custom_slider")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Automatic Study + Break Cycle Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("⚡ Automatic Study + Break Cycle", "⚡ ऑटोमैटिक पढ़ाई + ब्रेक चक्र", language),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Study Interval Selector
                        Column {
                            Text(
                                text = tr("Study Interval", "पढ़ाई का समय", language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$studyInterval ${tr("min", "मिनट", language)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Break Interval Selector
                        Column {
                            Text(
                                text = tr("Break Interval", "ब्रेक का समय", language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$breakInterval ${tr("min", "मिनट", language)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = SuccessEmerald
                            )
                        }

                        // Total Estimated Cycles
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = tr("Cycle Repeat", "चक्र पुनरावृत्ति", language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "~$estimatedCycles ${tr("cycles", "चक्र", language)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = tr(
                            "💡 During $breakInterval min breaks, blocked apps automatically unlock. When the break ends, Strict Lock automatically reactivates!",
                            "💡 $breakInterval मिनट के ब्रेक में सभी ब्लॉक ऐप्स अपने आप खुल जाएंगे। ब्रेक खत्म होते ही स्ट्रिक्ट लॉक फिर से चालू हो जाएगा!",
                            language
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            StrictWarningBanner(
                text = tr(
                    "⚠️ Once started, Strict Lock runs until total time expires.",
                    "⚠️ एक बार शुरू करने के बाद स्ट्रिक्ट लॉक समय समाप्त होने तक चलेगा।",
                    language
                )
            )

            Spacer(modifier = Modifier.height(14.dp))

            // START & LOCK Button
            Button(
                onClick = {
                    onConfirmTime(currentTotalMinutes, studyInterval, breakInterval)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("start_and_lock_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StrictLockRed,
                    contentColor = Color.White
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr("START & LOCK ($currentTotalMinutes MIN)", "START & LOCK ($currentTotalMinutes MIN)", language),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
