package com.example.model

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AccentPalette(
    val label: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val tertiaryHex: Long
) {
    ELECTRIC_CYAN("Electric Cyan", 0xFF38BDF8, 0xFF0EA5E9, 0xFF818CF8),
    EMERALD_MINT("Emerald Mint", 0xFF34D399, 0xFF10B981, 0xFF2DD4BF),
    WARM_AMBER("Warm Amber", 0xFFFBBF24, 0xFFF59E0B, 0xFFFB7185),
    CRIMSON_ROSE("Crimson Rose", 0xFFFB7185, 0xFFF43F5E, 0xFFC084FC),
    COBALT_INDIGO("Cobalt Indigo", 0xFF818CF8, 0xFF6366F1, 0xFF38BDF8),
    MONOCHROME_SLATE("Monochrome Slate", 0xFFE2E8F0, 0xFF94A3B8, 0xFF64748B),
    ONEPLUS_RED("OnePlus Red", 0xFFEB0028, 0xFFC4001D, 0xFFFF5A5F)
}

enum class FontChoice(val label: String) {
    PLUS_JAKARTA_SANS("Plus Jakarta Sans"),
    OUTFIT("Outfit"),
    SPACE_GROTESK("Space Grotesk"),
    JETBRAINS_MONO("JetBrains Mono"),
    PLAYFAIR_DISPLAY("Playfair Display")
}

enum class IconShapeOption(val label: String) {
    SQUIRCLE("Squircle"),
    CIRCLE("Circle"),
    ROUNDED_SQUARE("Rounded"),
    TEARDROP("Teardrop")
}

enum class BuiltInIconPack(val id: String, val label: String, val description: String) {
    SYSTEM("builtin:system", "System Original", "Full-color adaptive icons"),
    MONOCHROME("builtin:mono", "Monochrome Ink", "Tinted grayscale precision"),
    NEON_GLASS("builtin:neon", "Neon Glass", "Luminous accent-rimmed glass"),
    PASTEL_CLAY("builtin:pastel", "Pastel Clay", "Soft diffused matte tones"),
    MINIMAL_OUTLINE("builtin:outline", "Minimal Frame", "Subtle framed crisp icons")
}

enum class GridSpacingOption(val label: String, val horizontalDp: Int, val verticalDp: Int) {
    COMPACT("Compact", 6, 8),
    BALANCED("Balanced", 12, 14),
    AIRY("Airy", 18, 20)
}

enum class SecretGestureOption(val label: String, val description: String) {
    DOUBLE_TAP_HOME("Double-Tap Home", "Tap empty space on the home screen twice quickly"),
    TRIPLE_TAP_HOME("Triple-Tap Home", "Tap empty space on the home screen three times"),
    TWO_FINGER_SWIPE_UP("Two-Finger Swipe Up", "Swipe upward with two fingers on the home screen"),
    TWO_FINGER_SWIPE_DOWN("Two-Finger Swipe Down", "Swipe downward with two fingers on the home screen"),
    LONG_PRESS_EMPTY("Long-Press + Confirm", "Hold empty home space and choose Secret Vault")
}

enum class DrawerSortOption(val label: String) {
    NAME_ASC("A to Z"),
    NAME_DESC("Z to A"),
    RECENTLY_INSTALLED("Newest First"),
    MOST_USED("Most Used")
}

enum class AppCategory(val label: String) {
    ALL("All"),
    COMMUNICATION("Communication"),
    MEDIA("Media"),
    PRODUCTIVITY("Productivity"),
    GAMES("Games"),
    TOOLS("Tools"),
    SYSTEM("System")
}

enum class WallpaperOption(val id: String, val label: String) {
    AURORA("aurora", "Aurora Night"),
    DUNES("dunes", "Twilight Dunes"),
    PRISM("prism", "Obsidian Prism"),
    MIDNIGHT_SOLID("midnight", "Deep Obsidian"),
    LIGHT_MINIMAL("light_minimal", "Warm Alabaster"),
    CUSTOM_IMAGE("custom_image", "Custom Photo"),
    SYSTEM_WALLPAPER("system", "Device Wallpaper")
}

enum class BuiltInWidgetType(val label: String) {
    CLOCK_DATE("Minimal Clock & Date"),
    SYSTEM_STATUS("Device & Storage Pill"),
    QUICK_SEARCH("Quick Search Bar")
}

enum class LauncherStylePreset(val label: String, val description: String) {
    STOCK_PHONE("Stock Phone", "Borderless clock, bottom search pill & clean native feel"),
    MODERN_GLASS("Modern Glass", "Frosted glass widgets, aurora theme & custom shapes"),
    ONEPLUS("OnePlus Oxygen", "Red-accent dark OxygenOS feel, squircle icons & frosted search pill")
}

data class AppRef(
    val packageName: String,
    val activityName: String,
    val customLabel: String? = null
) {
    val key: String get() = "$packageName/$activityName"
}

sealed interface HomeItem {
    val id: String
    val page: Int
    val row: Int
    val col: Int

    data class AppShortcut(
        override val id: String,
        val appRef: AppRef,
        override val page: Int,
        override val row: Int,
        override val col: Int
    ) : HomeItem

    data class FolderItem(
        override val id: String,
        val name: String,
        val apps: List<AppRef>,
        override val page: Int,
        override val row: Int,
        override val col: Int
    ) : HomeItem

    data class WidgetItem(
        override val id: String,
        val appWidgetId: Int,
        val providerPackage: String,
        val providerClass: String,
        val label: String,
        val builtInType: BuiltInWidgetType?,
        override val page: Int,
        override val row: Int,
        override val col: Int,
        val colSpan: Int = 4,
        val rowSpan: Int = 1
    ) : HomeItem
}

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val category: AppCategory,
    val firstInstallTime: Long,
    val isSystemApp: Boolean
) {
    val key: String get() = "$packageName/$activityName"
    fun toAppRef(customLabel: String? = null) = AppRef(packageName, activityName, customLabel)
}

data class ExternalIconPackInfo(
    val packageName: String,
    val label: String
)

data class LauncherSettings(
    val isLauncherIconHiddenPref: Boolean = false,
    val autoHideWhenDefault: Boolean = true,
    val secretPinEnabled: Boolean = false,
    val secretPinSalt: String = "",
    val secretPinHash: String = "",
    val secretPinHint: String = "",
    val secretGesture: SecretGestureOption = SecretGestureOption.DOUBLE_TAP_HOME,
    val secretSearchCode: String = "*#8345#",
    val launcherStyle: LauncherStylePreset = LauncherStylePreset.ONEPLUS,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.ONEPLUS_RED,
    val fontChoice: FontChoice = FontChoice.OUTFIT,
    val iconSizeDp: Int = 56,
    val iconShape: IconShapeOption = IconShapeOption.SQUIRCLE,
    val selectedIconPackId: String = BuiltInIconPack.SYSTEM.id,
    val gridColumns: Int = 4,
    val gridRows: Int = 5,
    val gridSpacing: GridSpacingOption = GridSpacingOption.BALANCED,
    val dockSize: Int = 4,
    val showSearchBar: Boolean = true,
    val showIconLabels: Boolean = true,
    val showDrawerCategories: Boolean = true,
    val showSuggestedAppsInDrawer: Boolean = true,
    val drawerSort: DrawerSortOption = DrawerSortOption.NAME_ASC,
    val wallpaper: WallpaperOption = WallpaperOption.AURORA,
    val customWallpaperPath: String? = null,
    val wallpaperDimAlpha: Float = 0.12f,
    val hiddenPackages: Set<String> = emptySet(),
    val customAppLabels: Map<String, String> = emptyMap(),
    val appLaunchCounts: Map<String, Int> = emptyMap(),
    val dockApps: List<AppRef> = emptyList(),
    val homeItems: List<HomeItem> = emptyList(),
    val pageCount: Int = 2,
    val hasSeededDefaults: Boolean = false
)
