package app.agenttracker.look

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

enum class LookMode { LIGHT, DARK, PHONE }

enum class Meter(val label: String) { DOTS("Dots"), BAR("Bar"), THICK("Thick bar"), BLOCKS("Blocks"), LINE("Thin line") }

enum class LookFont(val label: String) { PHONE("Phone's font"), DOT("Dot"), INTER("Inter"), SERIF("Serif") }

/**
 * The colors a theme starts from. [fg], [appFg] and [muted] are preferred text colors, used while they stay readable;
 * without them text is black or white.
 */
data class Tones(
    val background: Int,
    val accent: Int,
    val page: Int,
    val card: Int,
    val fg: Int? = null,
    val appFg: Int? = null,
    val muted: Int? = null,
    val raised: Int? = null,
    val toggleOff: Int? = null,
)

/** A ready-made look. Null [light]/[dark] means the colors come from the wallpaper. */
enum class ThemeId(
    val title: String,
    val suits: String,
    val font: LookFont,
    val meter: Meter,
    val corners: Int,
    /** 0 = solid background, 100 = no background. */
    val seeThrough: Int,
    val weight: Int,
    val light: Tones?,
    val dark: Tones?,
) {
    ANDROID("Android", "Any phone. Colors come from your wallpaper.", LookFont.PHONE, Meter.BAR, 28, 0, 600, null, null),
    DOTS(
        "Dots", "Suits Nothing phones.", LookFont.DOT, Meter.DOTS, 26, 28, 700,
        light = Tones(rgb(0xFFFFFF), rgb(0x1B1918), rgb(0xEEEBE8), rgb(0xFFFFFF)),
        dark = Tones(
            rgb(0x000000), rgb(0xF4EFE9), rgb(0x000000), rgb(0x151312),
            fg = rgb(0xF4EFE9), appFg = rgb(0xF2ECE8), muted = rgb(0xA3958D), raised = rgb(0x1C1A19), toggleOff = rgb(0x3A3634),
        ),
    ),
    ONE_UI(
        "One UI", "Suits Samsung phones.", LookFont.PHONE, Meter.BAR, 26, 10, 700,
        light = Tones(rgb(0xFCFCFE), rgb(0x0A6FE8), rgb(0xF1F1F4), rgb(0xFFFFFF)),
        dark = Tones(rgb(0x17171A), rgb(0x4A98FF), rgb(0x000000), rgb(0x1B1B1E)),
    ),
    HYPER_OS(
        "HyperOS", "Suits Xiaomi, Redmi and POCO phones.", LookFont.PHONE, Meter.THICK, 20, 35, 500,
        light = Tones(rgb(0xF2F5FA), rgb(0x2F7BF6), rgb(0xF4F5F8), rgb(0xFFFFFF)),
        dark = Tones(rgb(0x2A2D33), rgb(0x5B9CFF), rgb(0x000000), rgb(0x242528)),
    ),
    COLOR_OS(
        "ColorOS", "Suits OPPO, realme and OnePlus phones.", LookFont.PHONE, Meter.BLOCKS, 16, 0, 700,
        light = Tones(rgb(0xFFFFFF), rgb(0x088A55), rgb(0xF3F4F2), rgb(0xFFFFFF)),
        dark = Tones(rgb(0x1C1E1D), rgb(0x38CF8B), rgb(0x0B0C0B), rgb(0x1C1E1D)),
    ),
    MINIMAL(
        "Minimal", "Any phone. Just the numbers, no background.", LookFont.PHONE, Meter.LINE, 12, 100, 500,
        light = Tones(rgb(0xFFFFFF), rgb(0x222222), rgb(0xFFFFFF), rgb(0xFFFFFF)),
        dark = Tones(rgb(0x000000), rgb(0xFFFFFF), rgb(0x000000), rgb(0x000000)),
    ),
}

/** What the user picked. Null means "from the theme". Defaults to the look LimitDots had before themes. */
data class LookSettings(
    val theme: ThemeId = ThemeId.DOTS,
    val mode: LookMode = LookMode.DARK,
    val accent: Int? = null,
    val background: Int? = null,
    val seeThrough: Int? = null,
    val corners: Int? = null,
    val meter: Meter? = null,
    val font: LookFont? = null,
) {
    /** Switching theme, or resetting, drops every change but keeps light or dark. */
    fun withTheme(t: ThemeId) = LookSettings(theme = t, mode = mode)
    val isChanged: Boolean get() = this != withTheme(theme)
}

/** What the phone contributes: dark mode, its wallpaper's main color (null = unknown) and wallpaper-based tones. */
data class SystemLook(
    val night: Boolean = true,
    val wallpaper: Int? = null,
    val light: Tones = Tones(rgb(0xE8DEF8), rgb(0x6750A4), rgb(0xFEF7FF), rgb(0xF3EDF7)),
    val dark: Tones = Tones(rgb(0x332D41), rgb(0xD0BCFF), rgb(0x141218), rgb(0x211F26)),
)

/** Colors for drawing on one surface. */
data class Inks(val fg: Int, val muted: Int, val off: Int, val accent: Int, val red: Int, /** Add "!": red alone isn't clear here. */ val warn: Boolean) {
    /** "86%", or "! 86%" when red alone wouldn't be a clear warning. */
    fun percent(pct: Int, red: Boolean) = if (red && warn) "! $pct%" else "$pct%"
}

/** A look with every choice settled, ready to draw with. */
data class Look(
    val dark: Boolean,
    val font: LookFont,
    val meter: Meter,
    val weight: Int,
    val corners: Int,
    /** Widget background, including how see-through it is. */
    val glass: Int,
    /** Text gets a soft shadow when there is hardly any background behind it. */
    val shadow: Boolean,
    val widget: Inks,
    val app: Inks,
    val page: Int,
    val card: Int,
    val raised: Int,
    val well: Int,
    val line: Int,
    val toggleOff: Int,
    val plan: Int,
    val action: Int,
    val onAction: Int,
) {
    /** The dot font is made for capitals. */
    fun title(s: String) = if (font == LookFont.DOT) s.uppercase() else s
}

fun resolveLook(s: LookSettings, sys: SystemLook = SystemLook()): Look {
    val t = s.theme
    val dark = when (s.mode) { LookMode.LIGHT -> false; LookMode.DARK -> true; LookMode.PHONE -> sys.night }
    val tones = (if (dark) t.dark else t.light) ?: if (dark) sys.dark else sys.light
    val background = s.background ?: tones.background
    val seeThrough = (s.seeThrough ?: t.seeThrough).coerceIn(0, 100)
    val accent = s.accent ?: tones.accent
    // The original look keeps its exact colors on every wallpaper.
    val original = t == ThemeId.DOTS && dark && s.background == null && s.seeThrough == null
    val behind = if (original) background else mix(background, sys.wallpaper ?: background, seeThrough / 100f)
    val widget = inks(behind, accent, tones.fg, tones.muted)
    val app = inks(tones.card, accent, tones.appFg ?: tones.fg, tones.muted)
    val action = if (t == ThemeId.DOTS && s.accent == null) app.fg else app.accent
    return Look(
        dark = dark,
        font = s.font ?: t.font,
        meter = s.meter ?: t.meter,
        weight = t.weight,
        corners = (s.corners ?: t.corners).coerceIn(0, MAX_CORNERS),
        glass = withAlpha(background, ((100 - seeThrough) * 255 / 100f).roundToInt()),
        shadow = seeThrough > 60,
        widget = widget,
        app = app,
        page = tones.page,
        card = tones.card,
        raised = tones.raised ?: mix(tones.card, app.fg, 0.1f),
        well = if (tones.page == tones.card) mix(tones.page, app.fg, 0.08f) else tones.page,
        line = withAlpha(app.fg, 0x1F),
        toggleOff = tones.toggleOff ?: mix(tones.card, app.fg, 0.2f),
        plan = if (t == ThemeId.DOTS) readable(GOLD, tones.card, app.fg, 3.0) else app.muted,
        action = action,
        onAction = if (contrast(BLACK, action) >= contrast(WHITE, action)) BLACK else WHITE,
    )
}

const val MAX_CORNERS = 36
const val RED = 0xFFE0262C.toInt()
private const val GOLD = 0xFFD4A666.toInt()
private const val WHITE = -1
private const val BLACK = 0xFF000000.toInt()
private const val SOFT_BLACK = 0xFF151312.toInt()

private fun inks(surface: Int, accent: Int, fg: Int?, muted: Int?): Inks {
    val ink = fg?.takeIf { contrast(it, surface) >= 4.5 }
        ?: if (contrast(WHITE, surface) >= 4.5 || contrast(WHITE, surface) >= contrast(SOFT_BLACK, surface)) WHITE else SOFT_BLACK
    val off = withAlpha(ink, 0x29)
    return Inks(
        fg = ink,
        muted = muted?.takeIf { contrast(it, surface) >= 4.5 } ?: readable(mix(surface, ink, 0.68f), surface, ink, 4.5),
        off = off,
        accent = readable(accent, surface, ink, 2.6),
        red = readable(RED, surface, ink, 3.0),
        warn = isReddish(accent) || contrast(RED, surface) < 2.6,
    )
}

/** Moves [color] towards [ink] until it stands out from [surface] by at least [min]. */
private fun readable(color: Int, surface: Int, ink: Int, min: Double): Int {
    for (step in 0..10) mix(color, ink, step / 10f).let { if (contrast(it, surface) >= min) return it }
    return ink
}

fun isReddish(color: Int): Boolean {
    val r = red(color); val g = green(color); val b = blue(color)
    val hi = max(r, max(g, b)); val spread = hi - min(r, min(g, b))
    if (hi != r || spread == 0 || spread < hi * 0.5) return false
    val hue = (g - b) * 60f / spread
    return hue > -25 && hue < 22
}

fun contrast(a: Int, b: Int): Double {
    val x = luminance(a); val y = luminance(b)
    return (max(x, y) + 0.05) / (min(x, y) + 0.05)
}

private fun luminance(c: Int): Double {
    fun f(v: Int) = (v / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
    return 0.2126 * f(red(c)) + 0.7152 * f(green(c)) + 0.0722 * f(blue(c))
}

/** [a] with [k] of [b] mixed in; always opaque. */
fun mix(a: Int, b: Int, k: Float): Int {
    fun f(x: Int, y: Int) = (x + (y - x) * k).roundToInt()
    return rgb((f(red(a), red(b)) shl 16) or (f(green(a), green(b)) shl 8) or f(blue(a), blue(b)))
}

private fun red(c: Int) = (c shr 16) and 0xFF
private fun green(c: Int) = (c shr 8) and 0xFF
private fun blue(c: Int) = c and 0xFF
private fun withAlpha(c: Int, a: Int) = (c and 0xFFFFFF) or (a shl 24)
private fun rgb(v: Int) = v or (0xFF shl 24)

/** The theme a new install starts with: the phone's own style when we know the brand, otherwise Android. */
fun themeForBrand(manufacturer: String?, brand: String?): ThemeId {
    val names = listOfNotNull(manufacturer, brand).map { it.trim().lowercase() }
    fun any(vararg of: String) = names.any { it in of }
    return when {
        any("nothing") -> ThemeId.DOTS
        any("samsung") -> ThemeId.ONE_UI
        any("xiaomi", "redmi", "poco") -> ThemeId.HYPER_OS
        any("oppo", "realme", "oneplus") -> ThemeId.COLOR_OS
        else -> ThemeId.ANDROID
    }
}
