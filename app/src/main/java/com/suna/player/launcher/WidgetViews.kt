package com.suna.player.launcher

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.SweepGradient
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import com.suna.player.R
import com.suna.player.data.Item
import com.suna.player.design.Art

internal enum class WidgetStyle(
    val title: String, val grid: String, val provider: Class<out PlayerWidget>, val layout: Int, val description: Int,
) {
    Minimal("Minimal", "4 × 1", PlayerWidget::class.java, R.layout.player_widget, R.string.widget_player_description),
    Artwork("Artwork", "4 × 2", ArtworkWidget::class.java, R.layout.widget_artwork, R.string.widget_artwork_description),
    Vinyl("Vinyl", "2 × 2", VinylWidget::class.java, R.layout.widget_vinyl, R.string.widget_vinyl_description),
    Lyrics("Lyrics", "4 × 2", LyricsWidget::class.java, R.layout.widget_lyrics, R.string.widget_lyrics_description),
    QuickMix("Quick mix", "2 × 2", QuickMixWidget::class.java, R.layout.widget_mix, R.string.widget_quickmix_description),
    Amoled("AMOLED", "4 × 1", AmoledWidget::class.java, R.layout.widget_amoled, R.string.widget_amoled_description);

    fun component(context: Context) = ComponentName(context, provider)
    val square get() = this == Vinyl || this == QuickMix
    val strip get() = this == Minimal || this == Amoled
}

internal data class WidgetState(
    val item: Item?,
    val playing: Boolean,
    val hasQueue: Boolean,
    val lyric: String? = null,
    val mixTitle: String? = null,
    val mixAvailable: Boolean = false,
)

// Only small, pre-cropped copies leave the process. Keep the same bitmap for both orientations.
internal data class WidgetArt(val cover: Bitmap? = null, val color: Int? = null)

internal fun Art.forWidget(style: WidgetStyle): WidgetArt {
    val source = bitmap?.takeUnless { it.config == Bitmap.Config.HARDWARE }
    val cover = when (style) {
        WidgetStyle.Vinyl -> source?.record()
        WidgetStyle.Artwork -> source?.square(256, 36f)
        WidgetStyle.QuickMix -> source?.square(256, 42f)
        WidgetStyle.Minimal -> source?.square(144, 32f)
        else -> null
    }
    val background = tint?.let { ColorUtils.blendARGB(0xff110f10.toInt(), it.toArgb(), .34f) }
    return WidgetArt(cover, background)
}

private fun Bitmap.coverPaint(size: Int): Paint {
    val scale = size.toFloat() / minOf(width, height)
    return Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).also { paint ->
        paint.shader = BitmapShader(this, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply {
                setScale(scale, scale)
                postTranslate((size - width * scale) / 2f, (size - height * scale) / 2f)
            })
        }
    }
}

private fun Bitmap.square(side: Int, radius: Float): Bitmap {
    val dest = createBitmap(side, side)
    Canvas(dest).drawRoundRect(0f, 0f, side.toFloat(), side.toFloat(), radius, radius, coverPaint(side))
    return dest
}

private fun Bitmap.record(): Bitmap {
    val dest = createBitmap(288, 288)
    val canvas = Canvas(dest)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val dark = Color.rgb(21, 20, 20)
    val shine = Color.rgb(77, 73, 69)
    paint.shader = SweepGradient(144f, 144f, intArrayOf(dark, shine, dark, dark, shine, dark, dark),
        floatArrayOf(0f, .115f, .20f, .50f, .615f, .70f, 1f))
    canvas.drawCircle(144f, 144f, 143f, paint)
    paint.shader = null
    paint.style = Paint.Style.STROKE
    for (r in 76..142 step 3) {
        paint.color = if (r % 4 == 0) 0x36ffffff else 0x18ffffff
        canvas.drawCircle(144f, 144f, r.toFloat(), paint)
    }
    canvas.translate(72f, 72f)
    canvas.drawCircle(72f, 72f, 72f, coverPaint(144))
    paint.style = Paint.Style.FILL
    paint.color = 0x88ffffff.toInt()
    canvas.drawCircle(72f, 72f, 9f, paint)
    paint.color = dark
    canvas.drawCircle(72f, 72f, 7f, paint)
    return dest
}

private fun Context.widgetLaunch(destination: String) = PendingIntent.getActivity(
    this, 12, launchIntent(destination), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
)

internal fun Context.widgetViews(
    state: WidgetState, art: WidgetArt?, width: Int, height: Int = 56,
    style: WidgetStyle = WidgetStyle.Minimal, preview: Boolean = false,
): RemoteViews {
    val item = state.item
    val large = resources.configuration.fontScale > 1.25f
    val hasQueue = state.hasQueue || preview
    val title = item?.title ?: getString(R.string.wordmark)
    val toggle = if (state.playing) R.drawable.ic_pause else R.drawable.ic_play
    val label = getString(when {
        !hasQueue -> R.string.widget_open
        state.playing -> R.string.widget_pause
        else -> R.string.widget_play
    })
    return RemoteViews(packageName, style.layout).apply {
        fun show(id: Int, visible: Boolean) = setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)
        fun cover(fallback: Int) {
            if (art?.cover != null) setImageViewBitmap(R.id.widget_cover, art.cover)
            else setImageViewResource(R.id.widget_cover, fallback)
        }
        fun click(id: Int, destination: String = "OPEN", command: WidgetCommand? = null) {
            if (!preview) setOnClickPendingIntent(id, if (command == null) widgetLaunch(destination)
                else widgetIntent(command, if (command == WidgetCommand.FAVORITE) item?.uri else null))
        }
        when (style) {
            WidgetStyle.QuickMix -> {
                cover(R.drawable.widget_mix_cover)
                val name = state.mixTitle ?: getString(R.string.widget_daily_mix)
                setTextViewText(R.id.widget_title, name)
                setInt(R.id.widget_title, "setMaxLines", if (large || height < 112) 1 else 2)
                setImageViewResource(R.id.widget_mix_action,
                    if (state.mixAvailable) R.drawable.ic_play else R.drawable.ic_lists)
                setContentDescription(R.id.widget, if (state.mixAvailable) getString(R.string.widget_mix_play, name)
                    else getString(R.string.widget_mix_change))
                click(R.id.widget, "MIX", if (state.mixAvailable) WidgetCommand.MIX else null)
                return@apply
            }
            WidgetStyle.Lyrics -> {
                setTextViewText(R.id.widget_title, item?.title ?: getString(R.string.widget_lyrics))
                setTextViewText(R.id.widget_line, state.lyric ?: getString(when {
                    preview -> R.string.tagline
                    item == null -> R.string.widget_lyrics_idle
                    else -> R.string.widget_lyrics_empty
                }))
                setInt(R.id.widget_line, "setMaxLines", if (height < 108 || large) 1 else 2)
                show(R.id.widget_title, !large || height >= 130)
                click(R.id.widget, if (state.hasQueue) "LYRICS" else "LIBRARY")
                return@apply
            }
            WidgetStyle.Vinyl -> {
                cover(R.drawable.widget_record)
                setContentDescription(R.id.widget_cover, "$label · $title")
                click(R.id.widget, command = WidgetCommand.TOGGLE.takeIf { hasQueue })
            }
            WidgetStyle.Artwork -> {
                cover(R.drawable.album_sleeve)
                setInt(R.id.widget_tint, "setColorFilter", art?.color ?: 0xff523326.toInt())
                val liked = item?.mark?.favorite == true
                setImageViewResource(R.id.widget_favorite, if (liked) R.drawable.ic_liked else R.drawable.ic_heart)
                setContentDescription(R.id.widget_favorite,
                    getString(if (liked) R.string.widget_unfavorite else R.string.widget_favorite))
                show(R.id.widget_favorite, item != null || preview)
                click(R.id.widget_favorite, command = WidgetCommand.FAVORITE)
            }
            WidgetStyle.Minimal -> {
                cover(R.drawable.suna)
                show(R.id.widget_cover, width >= 268 || width < 150)
            }
            WidgetStyle.Amoled -> {
                setTextColor(R.id.widget_title, Color.WHITE)
                setTextColor(R.id.widget_credit, Color.LTGRAY)
            }
        }
        setImageViewResource(R.id.widget_toggle, toggle)
        setContentDescription(R.id.widget_toggle, label)
        click(R.id.widget_toggle, command = WidgetCommand.TOGGLE.takeIf { hasQueue })
        if (style == WidgetStyle.Vinyl) return@apply

        val artwork = style == WidgetStyle.Artwork
        click(R.id.widget)
        setTextViewText(R.id.widget_title, title)
        setTextViewText(R.id.widget_credit, item?.credit ?:
            getString(if (state.hasQueue) R.string.widget_resume else R.string.tagline))
        show(R.id.widget_text, artwork || width >= 150)
        show(R.id.widget_credit, !large && height >= if (artwork) 96 else 44)
        show(R.id.widget_previous, hasQueue && width >= if (artwork) 250 else 280)
        show(R.id.widget_next, hasQueue && (artwork || width >= 216))
        click(R.id.widget_previous, command = WidgetCommand.PREVIOUS)
        click(R.id.widget_next, command = WidgetCommand.NEXT)
    }
}
