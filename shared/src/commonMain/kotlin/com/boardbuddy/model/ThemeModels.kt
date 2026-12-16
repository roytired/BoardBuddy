package com.boardbuddy.model

/**
 * Workspace brightness mode persisted offline in SQLite.
 */
enum class ThemeMode(
    val storageKey: String,
    val label: String
) {
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    fun toggled(): ThemeMode = if (this == LIGHT) DARK else LIGHT

    companion object {
        fun fromStorageKey(raw: String?): ThemeMode {
            val normalized = raw?.trim()?.lowercase() ?: return LIGHT
            return entries.firstOrNull {
                it.storageKey == normalized || it.name.lowercase() == normalized
            } ?: LIGHT
        }
    }
}

/**
 * Curated appearance presets providing paired Light and Dark color schemes.
 */
enum class ThemePreset(
    val storageKey: String,
    val displayName: String,
    val subtitle: String
) {
    SLATE("slate", "Slate", "Classic charcoal rail & crisp cobalt"),
    OCEAN("ocean", "Ocean", "Deep marine rail & coastal teal-blue"),
    FOREST("forest", "Forest", "Pine slate rail & calm emerald accents"),
    SUNSET("sunset", "Sunset", "Warm espresso rail & terracotta amber"),
    LAVENDER("lavender", "Lavender", "Plum indigo rail & crisp iris violet"),
    PAPER("paper", "Paper", "Warm study paper & classic sepia ink");

    companion object {
        fun fromStorageKey(raw: String?): ThemePreset {
            val normalized = raw?.trim()?.lowercase() ?: return SLATE
            return entries.firstOrNull {
                it.storageKey == normalized || it.name.lowercase() == normalized
            } ?: SLATE
        }
    }
}
