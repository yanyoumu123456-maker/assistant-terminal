package com.example.assistantkit.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class NavTab(val label: String, val icon: ImageVector)

/**
 * 底部导航：胶囊底 + 一块会滑动的实心指示器。
 *
 * 几何只有一个基准：胶囊内缩 INSET 之后按格数平分，滑块和图标都从同一格取宽、
 * 同一格取中心，所以滑块永远压在当前图标正中，格数改了也不会错位。
 *
 * 阴影只留在不动的胶囊上；会动的那一层被裁到胶囊轮廓内，按键反馈也只画在轮廓里，
 * 按下去不会在外部留下灰影。
 */
private val CapsuleShape = RoundedCornerShape(29.dp)
private val PillShape = RoundedCornerShape(25.dp)
private val INSET = 4.dp
private val DOCK_HEIGHT = 58.dp
private val PILL_HEIGHT = DOCK_HEIGHT - INSET * 2

@Composable
fun BottomDock(
    tabs: List<NavTab>,
    index: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tabs.isEmpty()) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        val cell = (maxWidth - INSET * 2) / tabs.size
        val pillWidth = cell - INSET * 2

        // 每个格子的中心（像素），由子项自己量出来；量不到时用格宽推算兜底
        val centers = remember { mutableStateMapOf<Int, Float>() }
        val density = LocalDensity.current
        val safeIndex = index.coerceIn(0, tabs.size - 1)
        val measuredCenter = centers[safeIndex]
        val targetX: Dp = if (measuredCenter != null) {
            INSET + with(density) { (measuredCenter.toDp() - pillWidth / 2) }
        } else {
            INSET + cell * safeIndex
        }
        val animatedX by animateDpAsState(
            targetValue = targetX,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessVeryLow
            ),
            label = "dockIndicator"
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(DOCK_HEIGHT)
                .shadow(
                    elevation = 18.dp,
                    shape = CapsuleShape,
                    clip = false,
                    ambientColor = Color(0x18101820),
                    spotColor = Color(0x26101820)
                )
                .background(Color(0xFAFFFFFF), CapsuleShape)
        ) {
            // 动的东西全进这一层，按胶囊轮廓裁掉，任何投影/按压都不会溢到外面
            Box(Modifier.fillMaxSize().clip(CapsuleShape)) {

                Box(
                    modifier = Modifier
                        .offset(x = animatedX, y = INSET)
                        .width(pillWidth)
                        .height(PILL_HEIGHT)
                        .background(Pal.acSoft, PillShape)
                        .border(1.dp, Pal.ac.copy(alpha = 0.12f), PillShape)
                )

                Row(
                    modifier = Modifier.fillMaxSize().padding(INSET),
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    tabs.forEachIndexed { i, tab ->
                        DockItem(
                            tab = tab,
                            selected = i == index,
                            cellWidth = cell,
                            pillWidth = pillWidth,
                            onMeasured = { centerPx -> centers[i] = centerPx },
                            onClick = { onSelect(i) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockItem(
    tab: NavTab,
    selected: Boolean,
    cellWidth: Dp,
    pillWidth: Dp,
    onMeasured: (Float) -> Unit = {},
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = LinearOutSlowInEasing),
        label = "dockPress"
    )

    Box(
        modifier = Modifier
            .width(cellWidth)
            .fillMaxHeight()
            .onGloballyPositioned { coords ->
                val b = coords.boundsInParent()
                onMeasured(b.left + b.width / 2f)
            }
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // 按压反馈：与滑块同宽同形的圆角块，只在这格内淡入淡出
        Box(
            Modifier
                .width(pillWidth)
                .height(PILL_HEIGHT)
                .background(Pal.ac.copy(alpha = 0.07f * pressAlpha), PillShape)
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = if (selected) Pal.acInk else Pal.t3,
                modifier = Modifier.size(18.dp)
            )
            Text(
                tab.label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) Pal.acInk else Pal.t3,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}
