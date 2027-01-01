package app.agenttracker.look

import android.app.WallpaperManager
import android.content.Context
import android.content.res.Configuration

/** Reads what the phone contributes to a look. Needs no permission; the wallpaper picture itself is never read. */
fun readSystemLook(context: Context): SystemLook {
    fun c(id: Int) = context.getColor(id)
    val wallpaper = runCatching {
        WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
    }.getOrNull()
    return SystemLook(
        night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES,
        wallpaper = wallpaper,
        light = Tones(
            background = c(android.R.color.system_accent2_100), accent = c(android.R.color.system_accent1_600),
            page = c(android.R.color.system_neutral1_10), card = c(android.R.color.system_neutral2_100),
        ),
        dark = Tones(
            background = c(android.R.color.system_accent2_800), accent = c(android.R.color.system_accent1_200),
            page = c(android.R.color.system_neutral1_900), card = c(android.R.color.system_neutral2_800),
        ),
    )
}
