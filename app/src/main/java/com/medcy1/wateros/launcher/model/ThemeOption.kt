package com.medcy1.wateros.launcher.model

enum class ThemeOption(val displayName: String) {
    VELOURS("Velours"),
    AMBRE("Ambre"),
    NOIR("Noir"),
    ;

    companion object {
        /** Stored names from older builds map to the nearest variant; anything unknown falls back to Velours. */
        fun fromStored(name: String?): ThemeOption = when (name) {
            "OLED" -> NOIR
            else -> entries.firstOrNull { it.name == name } ?: VELOURS
        }
    }
}
