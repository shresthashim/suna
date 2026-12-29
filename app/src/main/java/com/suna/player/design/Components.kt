package com.suna.player.design

import androidx.annotation.DrawableRes
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.suna.player.R
import com.suna.player.design.Dimensions.edge

@Composable
fun Glyph(@DrawableRes icon: Int, description: String? = null, size: Dp = 24.dp, tint: Color = LocalContentColor.current) {
    Icon(painterResource(icon), description, Modifier.size(size), tint)
}

@Composable
fun Action(
    @DrawableRes icon: Int, label: String, modifier: Modifier = Modifier, active: Boolean = false,
    size: Dp = 24.dp, tint: Color = if (active) colors.primary else LocalContentColor.current,
    enabled: Boolean = true, click: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val vibrate = LocalHaptics.current
    IconButton(onClick = {
        if (vibrate) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        click()
    }, modifier = modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
        .semantics { if (active) selected = true }, enabled = enabled) {
        Glyph(icon, label, size, if (enabled) tint else tint.copy(alpha = .38f))
    }
}

@Composable
fun PlayButton(playing: Boolean, size: Dp = 56.dp, loading: Boolean = false,
    background: Color = colors.primary, content: Color = colors.onPrimary, click: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val vibrate = LocalHaptics.current
    Box(Modifier.size(size).clip(CircleShape).background(background).clickable(role = Role.Button) {
        if (vibrate) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        click()
    }.semantics { contentDescription = if (playing || loading) "Pause" else "Play" },
        contentAlignment = Alignment.Center) {
        if (loading) CircularProgressIndicator(Modifier.size(size * .42f), color = content, strokeWidth = 2.dp)
        else Crossfade(playing, animationSpec = tween(if (LocalMotion.current) 120 else 0), label = "play") {
            Glyph(if (it) R.drawable.ic_pause else R.drawable.ic_play, size = size * .5f, tint = content)
        }
    }
}

@Composable
fun Line(text: String, modifier: Modifier = Modifier, style: TextStyle = type.titleMedium,
    color: Color = LocalContentColor.current, max: Int = 1) {
    val devanagari = text.any { it in '\u0900'..'\u097F' }
    val face = if (devanagari) style.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
        letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified) else style
    Text(text, modifier, color = color, style = face, maxLines = max, softWrap = max > 1 && text.length > 9,
        overflow = TextOverflow.Ellipsis)
}

@Composable
fun quantity(@androidx.annotation.PluralsRes name: Int, count: Int) =
    androidx.compose.ui.res.pluralStringResource(name, count, count)

@Composable
fun Small(text: String, modifier: Modifier = Modifier, max: Int = 1) =
    Line(text, modifier, type.bodyMedium, colors.onSurfaceVariant, max)

@Composable
fun Wordmark(width: Dp = 100.dp) {
    Image(painterResource(if (LocalDark.current) R.drawable.wordmark else R.drawable.wordmark_light),
        "suna.", Modifier.width(width).aspectRatio(171f/42))
}

@Composable
fun Header(title: String, back: (() -> Unit)? = null, tools: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = if (back == null) edge else 8.dp, end = 8.dp)
        .heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) Action(R.drawable.ic_back, "Back", click = back)
        Line(title, Modifier.weight(1f).semantics { heading() },
            if (back == null) type.headlineMedium else type.titleLarge, max = 2)
        tools()
    }
}

@Composable
fun Section(text: String, click: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (click != null) Modifier.clickable(onClick = click) else Modifier)
        .heightIn(min = 52.dp).padding(horizontal = edge), verticalAlignment = Alignment.CenterVertically) {
        Line(text, Modifier.weight(1f).semantics { heading() }, type.titleLarge, max = 2)
        if (click != null) Glyph(R.drawable.ic_right, size = 20.dp, tint = colors.onSurfaceVariant)
    }
}

@Composable
fun Pill(text: String, selected: Boolean, icon: Int? = null, compact: Boolean = false, click: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Tab, onClick = click)
        .semantics { this.selected = selected }, contentAlignment = Alignment.Center) {
        Row(Modifier.clip(CircleShape).background(if (selected) colors.primary else colors.surfaceContainer)
            .padding(horizontal = if (compact) 8.dp else 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val tint = if (selected) colors.onPrimary else colors.onSurface
            if (icon != null) Glyph(icon, size = 18.dp, tint = tint)
            Text(text, color = tint, style = type.titleSmall, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun RowAction(
    title: String, icon: Int? = null, subtitle: String? = null, destructive: Boolean = false,
    trailing: (@Composable () -> Unit)? = null, click: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().then(if (click != null) Modifier.clickable(role = Role.Button, onClick = click)
        else Modifier).heightIn(min = if (subtitle == null) 54.dp else 68.dp)
        .padding(horizontal = edge, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        val tint = if (destructive) colors.error else colors.onSurface
        if (icon != null) Glyph(icon, size = 22.dp, tint = tint)
        Column(Modifier.weight(1f)) {
            Text(title, style = type.titleMedium, color = tint)
            if (!subtitle.isNullOrEmpty()) Text(subtitle, style = type.bodyMedium, color = colors.onSurfaceVariant)
        }
        if (trailing != null) trailing()
        else if (click != null) Glyph(R.drawable.ic_right, size = 18.dp, tint = colors.onSurfaceVariant)
    }
}

@Composable
fun Empty(title: String, hint: String, button: String? = null, click: () -> Unit = {}) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // A list already scrolls its items. Standalone messages, such as the
        // lyrics prompt, must keep the action reachable in a short window.
        val content = if (constraints.hasBoundedHeight)
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()) else Modifier.fillMaxWidth()
        val short = maxHeight < 300.dp || LocalWindowInfo.current.containerDpSize.height < 520.dp
        if (short && maxWidth >= 540.dp) {
            val buttonWidth = minOf(250.dp, maxWidth * .38f)
            val showArtwork = !largeText && maxWidth >= 620.dp
            Row(content.padding(horizontal = edge, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (showArtwork) {
                    Image(painterResource(R.drawable.empty), null, Modifier.width(112.dp).aspectRatio(4 / 3f))
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = type.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(hint, style = type.bodyMedium, color = colors.onSurfaceVariant)
                }
                if (button != null) {
                    Button(onClick = click, modifier = Modifier.widthIn(max = buttonWidth).heightIn(min = 52.dp)) {
                        Text(button, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            Column(content.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.empty), null, Modifier.width(196.dp).aspectRatio(4 / 3f))
                Spacer(Modifier.height(16.dp))
                Text(title, style = type.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(hint, textAlign = TextAlign.Center, style = type.bodyLarge, color = colors.onSurfaceVariant)
                if (button != null) {
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = click, modifier = Modifier.heightIn(min = 52.dp)) {
                        Text(button, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
