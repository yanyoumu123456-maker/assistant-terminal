package com.example.assistantkit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * 使用须知：第一次进 App 弹一次，点同意才记下来；之后可以在设置页再打开看。
 * 文案按他给的来，没有多加条目。
 */
private val NOTICE_ITEMS = listOf(
    "本软件只供生活便利，不作为任何商业用途。",
    "请避免在助手指令里跟 AI 聊除记账、记待办以外的信息；聊天内容会发送给 DeepSeek 的服务器，请不要泄露密码、身份证号、银行卡号、住址这类个人信息。因此造成的负面影响（如余额快速消耗、账户被锁等）由使用者自行承担，开发者概不负责。",
    "本软件目前只做了西南政法大学的适配，欢迎各位自行改进；除 App 本身影响启动与崩溃的严重问题外，开发者不做其他改动。",
    "本软件不是学校官方产品，与西南政法大学及任何教务系统运营方无关。请只用你自己的账号与自己的 API Key，只读取本人的课表，不要高频或批量调用；如果学校规定禁止用程序读取课表，请立即停止使用本软件的导入功能。",
    "助手指令的回答由第三方模型生成，界面会标注「AI 生成」，内容可能出错，请自行核对后再据此行动。",
    "本软件仅提供生活便利，不保证数据准确与功能持续可用；课表、成绩等以教务系统为准，账目以你自己的记录为准，使用风险自担。"
)

@Composable
fun NoticeDialog(
    onAccept: () -> Unit,
    onDismiss: () -> Unit
) {
    NoScrimDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = true)
    ) {
        Column(
            Modifier
                .background(Pal.surface, RoundedCornerShape(18.dp))
                .padding(20.dp)
        ) {
            Text("使用须知", fontSize = 18.sp, fontWeight = FontWeight.W800, color = Pal.t1)
            Spacer(Modifier.height(4.dp))
            Text("用之前先看一眼，看完点下面同意", fontSize = 11.sp, color = Pal.t3)

            Spacer(Modifier.height(14.dp))

            Column(
                Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .background(Pal.bg, RoundedCornerShape(12.dp))
                    .border(1.dp, Pal.line, RoundedCornerShape(12.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                NOTICE_ITEMS.forEach { text ->
                    Text(
                        text,
                        fontSize = 12.sp,
                        color = Pal.t2,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(bottom = 14.dp)
                    )
                }

                Text("怎么开通 DeepSeek 的 API Key", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Pal.t1)
                Spacer(Modifier.height(6.dp))
                Text(
                    "登录 DeepSeek 开放平台（platform.deepseek.com），登录并完成实名认证，点击左侧「API keys」，随后点击「创建 API key」，复制 Key 后即完成。",
                    fontSize = 11.sp,
                    color = Pal.t2,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "注意！请不要泄露自己的 API Key，可能会造成盗刷。",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Pal.acInk,
                    lineHeight = 18.sp
                )
            }

            Spacer(Modifier.height(14.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Pal.ac, RoundedCornerShape(11.dp))
                    .clickable { onAccept() }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("我已阅读并同意", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Pal.surface)
            }
        }
    }
}
