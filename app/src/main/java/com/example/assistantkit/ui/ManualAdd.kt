package com.example.assistantkit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * 手填入口：助手关掉以后，台账和账本用这个加。
 * 一行按钮，点开是几个输入框，确认后交给调用方写进本地数据。
 */
@Composable
fun ManualAddCard(
    title: String,
    fields: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
    onConfirm: (List<String>) -> Unit
) {
    var open by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Pal.bg, RoundedCornerShape(13.dp))
            .border(1.dp, Pal.line, RoundedCornerShape(13.dp))
            .pressable { open = true }
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.acInk)
    }

    if (open) {
        var values by remember { mutableStateOf(fields.map { "" }) }
        NoScrimDialog(onDismissRequest = { open = false }) {
            Column(
                Modifier
                    .background(Pal.surface, RoundedCornerShape(16.dp))
                    .padding(18.dp)
            ) {
                Text(title.removePrefix("＋ "), fontSize = 15.sp, fontWeight = FontWeight.W800, color = Pal.t1)
                Spacer(Modifier.height(12.dp))
                fields.forEachIndexed { i, f ->
                    Text(f.second, fontSize = 10.sp, color = Pal.t3)
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .background(Pal.bg, RoundedCornerShape(9.dp))
                            .border(1.dp, Pal.line, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(Modifier.padding(horizontal = 10.dp)) {
                            BasicTextField(
                                value = values.getOrElse(i) { "" },
                                onValueChange = { v ->
                                    values = values.toMutableList().also { it[i] = v }
                                },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 12.sp, color = Pal.t1),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "取消",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.t2,
                        modifier = Modifier.pressable { open = false }.padding(8.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "保存",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Pal.surface,
                        modifier = Modifier
                            .background(Pal.ac, RoundedCornerShape(9.dp))
                            .pressable {
                                onConfirm(values)
                                open = false
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}
