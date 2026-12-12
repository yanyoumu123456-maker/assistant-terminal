package com.example.assistantkit.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assistantkit.data.Board
import com.example.assistantkit.data.UiPrefs

/**
 * 地图页只有一张图：底图由使用者在「设置 → 地图」里从相册导入。
 * 不再画标注点，也不再做教室号检索——那些点对不上自己的图，反而是噪音。
 */
/** 按目标宽度降采样解码，避免一张四千万像素的原图直接把内存撑爆。 */
private fun decodeScaled(path: String, targetWidth: Int): android.graphics.Bitmap? = runCatching {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / sample > targetWidth) sample *= 2
    val opts = android.graphics.BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
    }
    android.graphics.BitmapFactory.decodeFile(path, opts)
}.getOrNull()

@Composable
fun MapScreen(
    board: Board,
    modifier: Modifier = Modifier,
    focusRoom: String? = null
) {
    val context = LocalContext.current
    val spec = board.map

    val customFile = remember(spec.imageName) {
        val path = UiPrefs.mapImage(context)
        val f = java.io.File(path)
        if (path.isNotBlank() && f.exists()) f else null
    }
    val bitmap = remember(customFile) {
        customFile?.let { f -> decodeScaled(f.absolutePath, 2000) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Pal.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp)
    ) {
        Text(spec.title.ifBlank { "地图" }, fontSize = 12.sp, color = Pal.t3)
        Spacer(Modifier.height(6.dp))
        Text("地图", fontSize = 28.sp, fontWeight = FontWeight.W800, color = Pal.t1)

        Spacer(Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    16.dp, RoundedCornerShape(18.dp), clip = false,
                    ambientColor = Color(0x1A101820), spotColor = Color(0x2A101820)
                )
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFFF2F0EA))
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "校园地图",
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.FillWidth
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.4f)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                ) {
                    Text("还没放底图", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Pal.t3)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "去「设置 → 地图」里点「导入底图」，\n从相册选一张自己的校园图",
                        fontSize = 11.sp,
                        color = Pal.t3.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        if (bitmap != null) {
            Spacer(Modifier.height(10.dp))
            Text("底图存在本机，可随时在设置里换一张", fontSize = 10.sp, color = Pal.t3)
        }
    }
}
