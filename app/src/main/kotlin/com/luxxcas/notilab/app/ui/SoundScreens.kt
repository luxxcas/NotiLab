package com.luxxcas.notilab.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luxxcas.notilab.app.AppContainer
import com.luxxcas.notilab.core.model.BindingScope
import com.luxxcas.notilab.core.model.SoundBinding
import com.luxxcas.notilab.core.model.SoundProfile
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SoundProfilesScreen(state: UiState, onOpenChannel: (String) -> Unit) {
    val snap = state.snapshot
    var newName by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MText("声音方案", style = MiuixTheme.textStyles.title3)
        MText("声音/震动/弹出/锁屏在系统设置页修改；渠道创建后声音不可代码更改", style = MiuixTheme.textStyles.body2)
        snap.profiles.forEach { p ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MText(p.label, Modifier.weight(1f))
                MButton("系统设置") { onOpenChannel(p.channelId) }
            }
        }
        HorizontalDivider()
        MTextField(newName, { newName = it }, "新方案名称", Modifier.fillMaxWidth())
        MButton("新建方案") {
            if (newName.isNotBlank()) {
                val id = "sp_${System.currentTimeMillis()}"
                AppContainer.config?.upsertProfile(SoundProfile(id, newName.trim(), "notilab_$id"))
                AppContainer.context?.let { ChannelEnsure.ensure(AppContainer.config!!.snapshot().profiles) }
                newName = ""; state.refresh()
            }
        }
    }
}

@Composable
fun BindingsScreen(state: UiState) {
    val snap = state.snapshot
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MText("声音绑定矩阵", style = MiuixTheme.textStyles.title3)
        MText("优先级：规则显式指定 > 应用×类别 > 类别 > 应用 > 全局", style = MiuixTheme.textStyles.body2)
        snap.bindings.forEach { b ->
            MText("${b.scope} · ${b.targetKey.ifEmpty { "全局" }} → ${snap.profiles.firstOrNull { it.id == b.profileId }?.label ?: b.profileId}")
        }
        HorizontalDivider()
        MText("全局默认：${snap.profiles.firstOrNull { it.id == snap.bindings.firstOrNull { it.scope == BindingScope.GLOBAL }?.profileId }?.label ?: "未设置"}")
        MButton("设全局默认") {
            snap.profiles.firstOrNull()?.let { p ->
                AppContainer.config?.upsertBinding(SoundBinding(BindingScope.GLOBAL, "", p.id)); state.refresh()
            }
        }
        MText("类别：${snap.categories.map { it.label }.joinToString(" / ")}")
    }
}
