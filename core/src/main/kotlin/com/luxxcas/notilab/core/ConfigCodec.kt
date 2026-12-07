package com.luxxcas.notilab.core

import com.luxxcas.notilab.core.model.AppConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Single source of truth for config wire format (import/export + persistence). */
object ConfigCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(config: AppConfig): String = json.encodeToString(config)

    fun decode(raw: String): AppConfig = json.decodeFromString<AppConfig>(raw)
}
