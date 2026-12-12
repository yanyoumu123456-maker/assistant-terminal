package com.example.assistantkit.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 玻璃卡片：半透明白面 + 柔和投影 + 一像素亮边。
 * 这套是全局卡片的统一容器，阴影和圆角只在这里定，别处不要另写。
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    radius: Dp = 16.dp,
    elevation: Dp = 10.dp,
    alpha: Float = 0.98f,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(radius)
    Surface(
        modifier = modifier.shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = Color(0x14101820),
            spotColor = Color(0x22101820)
        ),
        shape = shape,
        color = Color.White.copy(alpha = alpha),
        border = BorderStroke(1.dp, Color(0x14000000))
    ) {
        Column(content = content)
    }
}
