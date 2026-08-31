package com.example.ui.model

import android.graphics.drawable.Drawable

data class AppInfo(
    val packageName: String,
    val appName: String,
    val isBlocked: Boolean = true,
    val category: AppCategory = AppCategory.SOCIAL,
    val icon: Drawable? = null,
    val isSystemApp: Boolean = false
)

enum class AppCategory(val titleEn: String, val titleHi: String) {
    ALL("All Apps", "सभी ऐप्स"),
    SOCIAL("Social Media", "सोशल मीडिया"),
    ENTERTAINMENT("Entertainment", "मनोरंजन"),
    GAMES("Games", "गेम्स"),
    BROWSER("Browsers", "ब्राउज़र"),
    OTHER("Other", "अन्य")
}
