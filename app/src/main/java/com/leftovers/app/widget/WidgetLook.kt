package com.leftovers.app.widget

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import com.leftovers.app.R
import com.leftovers.app.data.WidgetStyle

/** How the home-screen widgets look, as chosen in Settings: glass, dark or light. */
internal data class WidgetLook(
    /** The widget's background drawable. */
    val background: Int,
    val text: Color,
    val muted: Color,
    /** Behind a bar, and the plain buttons. */
    val track: Color,
    val button: Color,
    /** A bar's fill, and what's over budget. */
    val bar: Color,
    val negative: Color,
    /** Glass's see-through tint, as a colour: drawn so, One UI Home can blur what's behind it (#99). */
    val tint: Color? = null,
) {
    companion object {
        fun of(style: WidgetStyle) = when (style) {
            WidgetStyle.GLASS -> WidgetLook(R.drawable.widget_glass, Color(0xFFF5F5F7), Color(0xFFC2C2CC), Color(0x22FFFFFF), Color(0x24FFFFFF), Color(0xFFCDF46F), Color(0xFFF58A8A), tint = Color(0xB815151B))
            WidgetStyle.DARK -> WidgetLook(R.drawable.widget_dark, Color(0xFFF5F5F7), Color(0xFFA1A1AA), Color(0x22FFFFFF), Color(0xFF26262F), Color(0xFFCDF46F), Color(0xFFF58A8A))
            // On white the accent is too pale for a thin bar, so bars take a deeper green.
            WidgetStyle.LIGHT -> WidgetLook(R.drawable.widget_light, Color(0xFF16161D), Color(0xFF6B6B76), Color(0x14000000), Color(0x0F000000), Color(0xFF6E9F12), Color(0xFFD94848))
        }
    }
}

/** Over Samsung's blur: just enough shade to keep white text readable. */
private val ONE_UI_SHADE = Color(0x2E000000)

/**
 * What every widget sits on: its style's background, marked as the widget's background for the launcher. Glass, on
 * Android 12 and up, is its tint as a plain see-through colour with the light drawn over it, so Samsung's One UI Home
 * blurs the wallpaper behind it as it does its own widgets (#99); elsewhere it looks just as before.
 */
@Composable
internal fun WidgetSurface(look: WidgetLook, content: @Composable () -> Unit) {
    val tint = look.tint?.takeIf { Build.VERSION.SDK_INT >= 31 }
    // On One UI 7 and up the blur is Samsung's own, so it's left to show as theirs does: no edge, and only a faint
    // shade so white text still reads over a bright wallpaper (#99).
    val oneUiBlur = tint != null && Build.VERSION.SDK_INT >= 35 && Build.MANUFACTURER.equals("samsung", ignoreCase = true)
    Box(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(28.dp)
            .then(
                when {
                    oneUiBlur -> GlanceModifier.background(ONE_UI_SHADE)
                    tint != null -> GlanceModifier.background(tint)
                    else -> GlanceModifier.background(ImageProvider(look.background))
                },
            ),
    ) {
        if (tint != null && !oneUiBlur) Box(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_glass_edge))) {}
        content()
    }
}
