package com.example.assistantkit.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.assistantkit.data.Board
import com.example.assistantkit.data.Spot

/**
 * 地图页是空架子，不绑任何学校。
 *
 * 底图：在「设置 → 地图」里从相册导入，存到 App 私有目录，这里读文件；
 *      没导入就显示占位提示。
 * 标注：map.spots 里每条给 code（楼号/编号）、label、note、x、y（相对底图宽高的 0–1 比例）。
 * 找教室：拿教室号去跟 code 做前缀匹配，长的优先。
 */

private fun findSpot(room: String, spots: List<Spot>): Spot? {
    val q = room.trim().uppercase()
    if (q.isEmpty()) return null
    return spots
        .filter { it.code.isNotBlank() && q.startsWith(it.code.trim().uppercase()) }
        .maxByOrNull { it.code.length }
}

@Composable
fun MapScreen(
    board: Board,
    modifier: Modifier = Modifier,
    focusRoom: String? = null
) {
    val spec = board.map
    var query by remember { mutableStateOf(focusRoom ?: "") }
    var selected by remember { mutableStateOf("") }

    val matched = findSpot(query, spec.spots)
    val selCode = matched?.code ?: selected
    val selSpot = spec.spots.firstOrNull { it.code == selCode }

    val context = LocalContext.current


    val customImage = remember(spec.imageName) {
        val path = com.example.assistantkit.data.UiPrefs.mapImage(context)
        val f = java.io.File(path)
        if (path.isNotBlank() && f.exists()) f else null
    }
    val bitmap = remember(customImage) {
        customImage?.let { f ->
            runCatching { android.graphics.BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
        }
    }
    val imageId = remember(spec.imageName) {
        if (customImage != null || spec.imageName.isBlank()) 0
        else context.resources.getIdentifier(
            spec.imageName.substringBeforeLast('.').trim(),
            "drawable",
            context.packageName
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Pal.bg)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp)
    ) {
        Text(spec.title.ifBlank { "地图" }, fontSize = 12.sp, color = Pal.t3)
        Spacer(Modifier.height(6.dp))
        Text("找位置", fontSize = 28.sp, fontWeight = FontWeight.W800, color = Pal.t1)

        Spacer(Modifier.height(14.dp))

        if (matched != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Pal.acSoft,
                border = androidx.compose.foundation.BorderStroke(1.dp, Pal.ac.copy(alpha = 0.25f))
            ) {
                Column(Modifier.padding(15.dp)) {
                    Text(query.trim().uppercase(), fontSize = 20.sp, fontWeight = FontWeight.W800, color = Pal.acInk)
                    Spacer(Modifier.height(5.dp))
                    Text(
                        matched.label + if (matched.note.isNotBlank()) " · " + matched.note else "",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.acInk
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // 底图 + 标注
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    16.dp, RoundedCornerShape(18.dp), clip = false,
                    ambientColor = Color(0x1A101820), spotColor = Color(0x2A101820)
                )
        ) {
            val w = maxWidth
            val painter = if (imageId != 0) painterResource(imageId) else null
            val ratio = painter
                ?.let { p -> p.intrinsicSize.let { if (it.width > 0f) it.height / it.width else 0.75f } }
                ?: 0.75f
            val h = w * ratio

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(h)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFF2F0EA))
                    .border(1.dp, Pal.line, RoundedCornerShape(18.dp))
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = spec.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds
                    )
                } else if (painter != null) {
                    Image(
                        painter = painter,
                        contentDescription = spec.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            "还没放底图",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Pal.t3,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "去「设置 → 地图」里点「导入底图」，\n从相册选一张自己的校园图",
                            fontSize = 11.sp,
                            color = Pal.t3.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                            lineHeight = 16.sp
                        )
                    }
                }


                spec.spots.forEach { s ->
                    val on = s.code == selCode
                    Box(
                        modifier = Modifier
                            .offset(x = w * s.x - 13.dp, y = h * s.y - 13.dp)
                            .size(26.dp)
                            .background(if (on) Pal.ac else Color.White.copy(alpha = 0.92f), CircleShape)
                            .border(2.dp, if (on) Color.White else Pal.ac, CircleShape)
                            .clickable { selected = s.code },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(7.dp).background(if (on) Color.White else Pal.ac, CircleShape))
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Spacer(Modifier.height(16.dp))

        if (selSpot != null) {
            GlassCard(radius = 15.dp, elevation = 12.dp) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).background(Pal.ac, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                selSpot.label.take(2),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.W800,
                                color = Color.White
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(selSpot.label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Pal.t1)
                            if (selSpot.note.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(selSpot.note, fontSize = 11.sp, color = Pal.t3)
                            }
                        }
                    }

                    val here = board.timetable.filter { findSpot(it.room, spec.spots)?.code == selSpot.code }
                    if (here.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "这栋楼的课",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.W800,
                            color = Pal.t3,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        here.take(8).forEach { c ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "周" + "一二三四五六日".getOrNull(c.day - 1) + "　" + c.name,
                                    fontSize = 12.sp,
                                    color = Pal.t2,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(c.room, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Pal.t3)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (spec.samples.isNotEmpty()) {
            Text(
                "按编号找",
                fontSize = 11.sp,
                fontWeight = FontWeight.W800,
                color = Pal.t3,
                letterSpacing = 0.8.sp
            )
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                spec.samples.forEach { r ->
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = Pal.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Pal.line),
                        modifier = Modifier.clickable {
                            query = r
                            findSpot(r, spec.spots)?.let { selected = it.code }
                        }
                    ) {
                        Text(
                            r,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Pal.t2,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
