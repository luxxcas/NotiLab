package com.luxxcas.notilab.core.engine

import com.luxxcas.notilab.core.model.BindingScope
import com.luxxcas.notilab.core.model.ResolvedSound
import com.luxxcas.notilab.core.model.SoundBinding
import com.luxxcas.notilab.core.port.SoundProfileResolver

/** Pure resolution: explicit rule override > app x category > category > app > global. */
class SoundResolver : SoundProfileResolver {
    override fun resolve(
        packageName: String,
        categoryId: String?,
        ruleOverrideProfileId: String?,
        bindings: List<SoundBinding>
    ): ResolvedSound {
        if (ruleOverrideProfileId != null) return ResolvedSound(ruleOverrideProfileId, null)
        if (categoryId != null) {
            bindings.firstOrNull { it.enabled && it.scope == BindingScope.APP_CATEGORY && it.targetKey == "$packageName|$categoryId" }
                ?.let { return ResolvedSound(it.profileId, it.scope) }
            bindings.firstOrNull { it.enabled && it.scope == BindingScope.CATEGORY && it.targetKey == categoryId }
                ?.let { return ResolvedSound(it.profileId, it.scope) }
        }
        bindings.firstOrNull { it.enabled && it.scope == BindingScope.APP && it.targetKey == packageName }
            ?.let { return ResolvedSound(it.profileId, it.scope) }
        bindings.firstOrNull { it.enabled && it.scope == BindingScope.GLOBAL }
            ?.let { return ResolvedSound(it.profileId, it.scope) }
        return ResolvedSound(null, null)
    }
}
