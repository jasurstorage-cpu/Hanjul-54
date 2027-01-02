package studio.hanjul.writing

import androidx.compose.animation.core.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

val LocalMotion = staticCompositionLocalOf { true }

// Only the incoming page exists. Never keep a second editor or repeat an effect
// while transitioning, and never use draft text or the clock as a transition key.
@Composable fun Modifier.paperEnter(stage: Any?, initial: Boolean = true): Modifier {
    if (!LocalMotion.current) return this
    val progress = remember { Animatable(if (initial) 0f else 1f) }
    val first = remember { mutableStateOf(true) }
    LaunchedEffect(stage) {
        val skip = first.value && !initial
        first.value = false
        if (!skip) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(165, easing = LinearOutSlowInEasing))
        }
    }
    return graphicsLayer {
        val remaining = 1f - progress.value
        translationY = 7.dp.toPx() * remaining
        alpha = 1f - .16f * remaining
    }
}

@Composable fun Modifier.paperFill(fraction: Float): Modifier {
    val target = fraction.coerceIn(0f, 1f)
    if (!LocalMotion.current) return fillMaxWidth(target)
    val amount = animateFloatAsState(target, tween(170), label = "Progress")
    return fillMaxWidth().graphicsLayer {
        transformOrigin = TransformOrigin(0f, .5f)
        scaleX = amount.value
    }
}

// The hit target stays fixed. Feedback is drawn inside the visible shape.
@Composable private fun Modifier.feedback(
    source: MutableInteractionSource,
    capsule: Boolean = false,
    selected: Boolean = false
): Modifier {
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val motion = LocalMotion.current
    val ink = if (selected) paint.onAccent else paint.ink
    val depth = if (motion) animateFloatAsState(
        if (pressed) 1f else 0f, tween(if (pressed) 65 else 125), label = "Press"
    ) else null
    return graphicsLayer {
        val scale = 1f - (depth?.value ?: 0f) * (if (capsule) .055f else .022f)
        scaleX = scale
        scaleY = scale
    }.drawWithContent {
        drawContent()
        val amount = depth?.value ?: if (pressed) 1f else 0f
        if (amount > 0f || focused) {
            val radius = if (capsule) size.minDimension / 2f else 14.dp.toPx()
            drawRoundRect(ink.copy(alpha = if (focused) .17f else .13f * amount),
                cornerRadius = CornerRadius(radius, radius))
        }
    }
}

@Composable fun Modifier.paperClick(
    enabled: Boolean = true, role: Role? = null, onClick: () -> Unit
): Modifier {
    val source = remember { MutableInteractionSource() }
    return clickable(source, indication = null, enabled = enabled, role = role, onClick = onClick)
        .feedback(source)
}

@Composable fun Modifier.paperTab(selected: Boolean, bottom: Boolean = false, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val target = selectable(selected, source, indication = null, role = Role.Tab, onClick = onClick)
    if (!bottom) return target.feedback(source)
    val color = if (selected) paint.accent else Color.Transparent
    val enlargement = if (LocalMotion.current) animateFloatAsState(
        if (selected) 1f else 0f, tween(160, easing = LinearOutSlowInEasing), label = "Tab"
    ) else null
    return target.padding(5.dp).feedback(source, capsule = true, selected = selected)
        .clip(CircleShape).drawWithContent {
            if (selected) {
                val scale = .86f + .14f * (enlargement?.value ?: 1f)
                val width = size.width * scale
                val radius = size.height / 2f
                drawRoundRect(color, androidx.compose.ui.geometry.Offset((size.width - width) / 2f, 0f),
                    androidx.compose.ui.geometry.Size(width, size.height), CornerRadius(radius, radius))
            }
            drawContent()
        }
}

// For short explanations only. Editors disappear immediately to release focus.
@Composable fun PaperReveal(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    if (!LocalMotion.current) {
        if (visible) Column(content = content)
        return
    }
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(180), expandFrom = Alignment.Top) + fadeIn(tween(135)),
        exit = shrinkVertically(tween(135), shrinkTowards = Alignment.Top) + fadeOut(tween(95))
    ) { Column(content = content) }
}
