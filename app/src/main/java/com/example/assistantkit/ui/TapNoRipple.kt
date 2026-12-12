package com.example.assistantkit.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale

/**
 * 点得动、不画灰色方块，改成「弹性下沉」：
 * 按下缩到 97%，松手用弹簧弹回，带一点点过冲。
 */
@Composable
fun Modifier.pressable(
    pressedScale: Float = 0.97f,
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    onClick: () -> Unit
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "pressScale"
    )
    // 先裁圆角再点击，波纹就被限制在圆角形状里，不会再出现灰色方片
    return this
        .scale(scale)
        .clip(shape)
        .clickable(
            interactionSource = source,
            indication = androidx.compose.material3.ripple(
                bounded = true,
                color = androidx.compose.material3.LocalContentColor.current
            ),
            onClick = onClick
        )
}

/** 兼容旧写法：跟 pressable 一样，只是没有缩放。 */
@Composable
fun Modifier.tapNoRipple(onClick: () -> Unit): Modifier = this.clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onClick = onClick
)
