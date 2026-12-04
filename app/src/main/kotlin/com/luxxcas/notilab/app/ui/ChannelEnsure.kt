package com.luxxcas.notilab.app.ui

import com.luxxcas.notilab.app.AppContainer
import com.luxxcas.notilab.core.model.SoundProfile
import com.luxxcas.notilab.notification.channel.ChannelManager

object ChannelEnsure {
    fun ensure(profiles: List<SoundProfile>) {
        AppContainer.context?.let { ChannelManager.ensureChannels(it, profiles) }
    }
}
