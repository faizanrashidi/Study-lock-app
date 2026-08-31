package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.AppBlockDetector
import com.example.ui.components.tr
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.FocusPrimary
import com.example.ui.theme.StrictLockAmber
import com.example.ui.theme.StrictLockRed
import com.example.ui.theme.SuccessEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsScreen(
    hasAccessibility: Boolean,
    hasUsageStats: Boolean,
    hasOverlay: Boolean,
    language: String,
    onRefreshPermissions: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = tr("Android Permissions & Setup", "अनुमतियाँ व सुरक्षा सेटअप", language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("permissions_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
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
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {

            // Android Standards explanation
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = tr("Android Supported Mechanisms", "एंड्रॉइड समर्थित कार्यप्रणाली", language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = tr(
                            "Study Lock operates strictly within Android's official APIs (Accessibility & Usage Stats) to intercept distracting apps without requiring root or dangerous system hacks.",
                            "स्टडी लॉक बिना किसी रूट या अनधिकृत हैक्स के, आधिकारिक एंड्रॉइड एपीआई (एक्सेसिबिलिटी और यूसेज एक्सेस) के माध्यम से काम करता है।",
                            language
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Accessibility Service
            PermissionCard(
                title = tr("Accessibility Service (Recommended)", "एक्सेसिबिलिटी सर्विस (सुझावित)", language),
                description = tr(
                    "Enables instant detection when a blocked distracting app is opened and launches the Study Lock screen.",
                    "ब्लॉक किए गए ऐप के खुलते ही तुरंत डिटेक्ट करके स्टडी लॉक स्क्रीन दिखाता है।",
                    language
                ),
                icon = Icons.Default.Accessibility,
                isGranted = hasAccessibility,
                buttonText = tr("Enable Accessibility", "एक्सेसिबिलिटी चालू करें", language),
                onGrantClick = {
                    AppBlockDetector.openAccessibilitySettings(context)
                },
                testTag = "grant_accessibility_button"
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 2. Display Over Other Apps
            PermissionCard(
                title = tr("Display Over Other Apps", "अन्य ऐप्स के ऊपर दिखाएं", language),
                description = tr(
                    "Allows the Study Lock screen to appear over distracting apps during an active session.",
                    "सक्रिय सत्र के दौरान ध्यान भटकाने वाले ऐप्स पर तुरंत लॉक स्क्रीन ओवरले दिखाने की अनुमति देता है।",
                    language
                ),
                icon = Icons.Default.Layers,
                isGranted = hasOverlay,
                buttonText = tr("Grant Overlay Permission", "ओवरले अनुमति दें", language),
                onGrantClick = {
                    AppBlockDetector.openOverlaySettings(context)
                },
                testTag = "grant_overlay_button"
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 3. Usage Stats Access
            PermissionCard(
                title = tr("App Usage Access", "ऐप यूसेज एक्सेस", language),
                description = tr(
                    "Serves as a reliable watchdog backup to detect foreground apps in background mode.",
                    "बैकग्राउंड मोड में अग्रभूमि ऐप्स का पता लगाने के लिए बैकअप के रूप में कार्य करता है।",
                    language
                ),
                icon = Icons.Default.QueryStats,
                isGranted = hasUsageStats,
                buttonText = tr("Grant Usage Access", "यूसेज एक्सेस दें", language),
                onGrantClick = {
                    AppBlockDetector.openUsageStatsSettings(context)
                },
                testTag = "grant_usage_stats_button"
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Test Lock Overlay Preview Button
            Button(
                onClick = {
                    AppBlockDetector.triggerLockOverlay(
                        context = context,
                        blockedPackage = "com.google.android.youtube",
                        remainingMillis = 5076000L // e.g. 01:24:36
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("test_overlay_preview_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StrictLockAmber,
                    contentColor = Color.White
                )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr("PREVIEW STUDY LOCK SCREEN", "स्टडी लॉक स्क्रीन का पूर्वावलोकन", language),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    icon: ImageVector,
    isGranted: Boolean,
    buttonText: String,
    onGrantClick: () -> Unit,
    testTag: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isGranted) SuccessEmerald.copy(alpha = 0.15f) else FocusPrimary.copy(alpha = 0.15f)
                        )
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isGranted) SuccessEmerald else FocusPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isGranted) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Active",
                                tint = SuccessEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Active / Granted",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = SuccessEmerald
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!isGranted) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onGrantClick,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag)
                ) {
                    Text(
                        text = buttonText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
