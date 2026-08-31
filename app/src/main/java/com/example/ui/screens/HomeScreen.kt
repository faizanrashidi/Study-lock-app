package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.LargeCountdownGauge
import com.example.ui.components.StatCard
import com.example.ui.components.formatMillisToHms
import com.example.ui.components.formatMinutesToHours
import com.example.ui.components.tr
import com.example.ui.model.StudyUiState
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.FocusPrimary
import com.example.ui.theme.StrictLockAmber
import com.example.ui.theme.StrictLockRed
import com.example.ui.theme.SuccessEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: StudyUiState,
    onStartSessionRequest: (durationMinutes: Int, studyIntervalMin: Int, breakIntervalMin: Int) -> Unit,
    onNavigateToApps: () -> Unit,
    onNavigateToStats: () -> Unit,
    onNavigateToPermissions: () -> Unit,
    onToggleLanguage: () -> Unit,
    onDismissCompletion: () -> Unit
) {
    var showTimeSheet by remember { mutableStateOf(false) }
    var pendingDuration by remember { mutableIntStateOf(60) }
    var pendingStudyInterval by remember { mutableIntStateOf(uiState.studyIntervalMinutes) }
    var pendingBreakInterval by remember { mutableIntStateOf(uiState.breakIntervalMinutes) }
    var showFinalConfirmation by remember { mutableStateOf(false) }

    val lang = uiState.language

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (uiState.isCurrentlyInBreak) SuccessEmerald
                                    else if (uiState.isStrictLockActive) StrictLockRed
                                    else FocusPrimary
                                )
                        ) {
                            Icon(
                                imageVector = if (uiState.isCurrentlyInBreak) Icons.Default.Timer
                                else if (uiState.isStrictLockActive) Icons.Default.Lock
                                else Icons.Default.Security,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Study Lock",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (uiState.isCurrentlyInBreak) tr("☕ BREAK TIME (APPS UNLOCKED)", "☕ ब्रेक का समय (ऐप्स अनलॉक)", lang)
                                else if (uiState.isStrictLockActive) "STRICT LOCK ACTIVE (CYCLE ${uiState.currentCycleNumber}/${uiState.totalCyclesCount})"
                                else tr("Focus & Anti-Distraction", "अध्ययन फोकस ऐप", lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.isCurrentlyInBreak) SuccessEmerald
                                else if (uiState.isStrictLockActive) StrictLockAmber
                                else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                },
                actions = {
                    // Language Switch Button
                    FilterChip(
                        selected = true,
                        onClick = onToggleLanguage,
                        label = {
                            Text(
                                text = if (lang == "hi") "हिन्दी (HI)" else "English (EN)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = "Language",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            selectedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.padding(end = 8.dp).testTag("language_toggle_button")
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            if (uiState.isStrictLockActive) {
                // ==========================================
                // ACTIVE STRICT LOCK STATE
                // (NO STOP, NO CANCEL, NO PAUSE, NO EDIT)
                // ==========================================

                // Strict Lock / Break Header Badge
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (uiState.isCurrentlyInBreak) SuccessEmerald.copy(alpha = 0.18f)
                        else StrictLockRed.copy(alpha = 0.15f)
                    ),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.horizontalGradient(
                            if (uiState.isCurrentlyInBreak) listOf(SuccessEmerald, CyanAccent)
                            else listOf(StrictLockRed, StrictLockAmber)
                        )
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (uiState.isCurrentlyInBreak) SuccessEmerald else StrictLockRed)
                        ) {
                            Icon(
                                imageVector = if (uiState.isCurrentlyInBreak) Icons.Default.Timer else Icons.Default.Lock,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = if (uiState.isCurrentlyInBreak) "☕ " + tr("BREAK TIME • APPS UNLOCKED", "ब्रेक का समय • ऐप्स अनलॉक", lang)
                                else "🔒 " + tr("STUDY SPRINT ACTIVE", "सख्त अध्ययन लॉक चालू", lang),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = if (uiState.isCurrentlyInBreak) SuccessEmerald else StrictLockRed
                            )
                            Text(
                                text = if (uiState.isCurrentlyInBreak) tr("Take rest. Blocked apps will re-lock automatically when break ends!", "आराम करें। ब्रेक खत्म होने पर ऐप्स स्वतः लॉक हो जाएंगे!", lang)
                                else "Cycle ${uiState.currentCycleNumber} of ${uiState.totalCyclesCount} • " + tr("Do Not Disturb", "कोई रुकावट नहीं", lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Big Countdown Circular Gauge (Shows active phase countdown + overall duration)
                LargeCountdownGauge(
                    remainingMillis = if (uiState.currentPhaseRemainingMillis > 0) uiState.currentPhaseRemainingMillis else uiState.remainingMillis,
                    totalMillis = if (uiState.currentPhaseTotalMillis > 0) uiState.currentPhaseTotalMillis else uiState.totalDurationMillis,
                    progress = if (uiState.currentPhaseTotalMillis > 0) uiState.phaseProgressFraction else uiState.progressFraction,
                    isStrict = !uiState.isCurrentlyInBreak,
                    modifier = Modifier.testTag("active_timer_gauge")
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Progress Bar & Percentage
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Total Session Progress", "कुल सत्र प्रगति", lang),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${(uiState.progressFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = CyanAccent
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        LinearProgressIndicator(
                            progress = { uiState.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                            color = CyanAccent,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        val endTimeFormatted = remember(uiState.sessionEndTime) {
                            val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
                            sdf.format(Date(uiState.sessionEndTime))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "⏱ " + tr("Total Left", "कुल शेष", lang) + ": " + formatMillisToHms(uiState.remainingMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (uiState.isCurrentlyInBreak) "🔓 ${tr("Break Active", "ब्रेक चालू", lang)}"
                                else "🚫 ${uiState.blockedAppsCount} " + tr("Apps Blocked", "ऐप्स ब्लॉक", lang),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.isCurrentlyInBreak) SuccessEmerald else StrictLockAmber
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Explicit Strict Lock Disclaimer Box
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = StrictLockRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = tr("Strict Anti-Bypass Enforced", "स्ट्रिक्ट लॉक सक्रिय है", lang),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = StrictLockRed
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = tr(
                                "No Stop, Cancel, Pause, or Time Reduction is allowed. The lock will automatically release when the timer reaches 00:00:00.",
                                "कोई Stop, Cancel, Pause या Time कम करने की अनुमति नहीं है। टाइमर 00:00:00 होने पर ही लॉक स्वतः समाप्त होगा।",
                                lang
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

            } else {
                // ==========================================
                // IDLE STATE (NO ACTIVE SESSION)
                // ==========================================

                // Today's Focus Hero Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(4.dp, RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = tr("Today's Focus", "Today's Focus", lang),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = formatMinutesToHours(uiState.todayFocusMinutes),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tr("Target your study time without distractions", "बिना किसी distraction के पढ़ाई करें", lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Stats Summary Row: Blocked Apps, Completed Sessions, Streak
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard(
                        title = tr("Blocked Apps", "Blocked Apps", lang),
                        value = "${uiState.blockedAppsCount}",
                        icon = Icons.Default.Apps,
                        accentColor = StrictLockAmber,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToApps() }
                            .testTag("blocked_apps_stat_card")
                    )

                    StatCard(
                        title = tr("Completed", "Completed", lang),
                        value = "${uiState.completedSessionsCount}",
                        icon = Icons.Default.CheckCircle,
                        accentColor = SuccessEmerald,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToStats() }
                            .testTag("completed_sessions_stat_card")
                    )

                    StatCard(
                        title = tr("Streak", "Streak", lang),
                        value = "${uiState.streakDays}d",
                        icon = Icons.Default.LocalFireDepartment,
                        accentColor = StrictLockRed,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onNavigateToStats() }
                            .testTag("streak_stat_card")
                    )
                }

                // Permissions notice banner if not yet fully granted
                if (!uiState.hasAccessibilityPermission || !uiState.hasUsagePermission || !uiState.hasOverlayPermission) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToPermissions() }
                            .testTag("permission_warning_card"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = StrictLockAmber.copy(alpha = 0.12f)
                        ),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = Brush.horizontalGradient(
                                listOf(StrictLockAmber, StrictLockRed)
                            )
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = StrictLockAmber,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("Permissions Recommended", "अनुमतियाँ आवश्यक हैं", lang),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = tr("Tap to enable App Blocker & Lock Screen permissions", "ऐप ब्लॉकर और लॉक स्क्रीन सक्षम करने के लिए टैप करें", lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = StrictLockAmber,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Big Main Action Button: START STUDY SESSION
                Button(
                    onClick = { showTimeSheet = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .testTag("start_study_session_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FocusPrimary,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "START STUDY SESSION",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Quick Preset Duration Row
                Text(
                    text = tr("Quick Start Presets", "क्विक स्टार्ट विकल्प", lang),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickPresets = listOf(
                        15 to ("15m" to "15मि."),
                        30 to ("30m" to "30मि."),
                        60 to ("1h" to "1घं."),
                        120 to ("2h" to "2घं.")
                    )

                    for ((mins, labels) in quickPresets) {
                        OutlinedButton(
                            onClick = {
                                pendingDuration = mins
                                showFinalConfirmation = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_preset_${mins}m_button")
                        ) {
                            Text(
                                text = if (lang == "hi") labels.second else labels.first,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Blocked Apps Shortcut Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToApps() }
                        .testTag("customize_blocked_apps_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(CyanAccent.copy(alpha = 0.15f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Apps,
                                contentDescription = null,
                                tint = CyanAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Distracting Apps to Block", "ब्लॉक करने के लिए ऐप्स", lang),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${uiState.blockedAppsCount} " + tr("apps configured for strict lock", "ऐप्स स्ट्रिक्ट लॉक के लिए चुने गए", lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Focus quote / motivation card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "💡 " + tr("Strict Lock Rule", "सख्त नियम", lang),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = tr(
                                "\"Once you start the timer, commit fully. No excuses, no cancellation. True discipline creates mastery.\"",
                                "\"एक बार टाइमर शुरू करने के बाद, पूरा ध्यान पढ़ाई पर लगाएं। कोई बहाना नहीं, कोई कैंसलेशन नहीं।\"",
                                lang
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Step 1: Time Selection Bottom Sheet
    if (showTimeSheet) {
        TimeSelectionSheet(
            language = lang,
            initialStudyInterval = pendingStudyInterval,
            initialBreakInterval = pendingBreakInterval,
            onDismiss = { showTimeSheet = false },
            onConfirmTime = { durationMinutes, studyIntervalMin, breakIntervalMin ->
                pendingDuration = durationMinutes
                pendingStudyInterval = studyIntervalMin
                pendingBreakInterval = breakIntervalMin
                showTimeSheet = false
                showFinalConfirmation = true
            }
        )
    }

    // Step 2: Final Confirmation Dialog
    if (showFinalConfirmation) {
        StartConfirmationDialog(
            durationMinutes = pendingDuration,
            blockedAppsCount = uiState.blockedAppsCount,
            studyIntervalMin = pendingStudyInterval,
            breakIntervalMin = pendingBreakInterval,
            language = lang,
            onDismiss = { showFinalConfirmation = false },
            onStartNow = {
                showFinalConfirmation = false
                onStartSessionRequest(pendingDuration, pendingStudyInterval, pendingBreakInterval)
            }
        )
    }

    // Celebration dialog on 00:00 completion
    if (uiState.showCompletionCelebration) {
        SessionCompletionDialog(
            durationMinutes = uiState.completedSessionMinutes,
            language = lang,
            onDismiss = onDismissCompletion
        )
    }
}
