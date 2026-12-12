package com.example.assistantkit.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/**
 * 跟系统 Dialog 一样用，但把窗口的暗色遮罩关掉——
 * 之前点按钮会先糊一层灰，就是系统弹窗默认的 dim 值。
 * 参数名和 Dialog 一致，调用处直接换名字即可。
 */
@Composable
fun NoScrimDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        val view = LocalView.current
        LaunchedEffect(Unit) {
            runCatching {
                (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
            }
        }
        content()
    }
}
