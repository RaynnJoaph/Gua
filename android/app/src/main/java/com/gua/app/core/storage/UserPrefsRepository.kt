package com.gua.app.core.storage

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.guaPrefs by preferencesDataStore(name = "gua_user_prefs")

data class UserProfile(
    val uid: String,
    val nickname: String,
    val avatarId: Int,
    val joinMicEnabled: Boolean,
    val liveVolume: Float,
    val voiceVolume: Int
)

/**
 * 本地用户身份与偏好存储（免登录，不保存最近访问房间历史）。
 */
class UserPrefsRepository(private val context: Context) {

    private object Keys {
        val UID = stringPreferencesKey("uid")
        val NICKNAME = stringPreferencesKey("nickname")
        val AVATAR_ID = intPreferencesKey("avatar_id")
        val JOIN_MIC = booleanPreferencesKey("join_mic_enabled")
        val LIVE_VOLUME = floatPreferencesKey("live_volume")
        val VOICE_VOLUME = intPreferencesKey("voice_volume")
    }

    val profileFlow: Flow<UserProfile> = context.guaPrefs.data.map { prefs ->
        UserProfile(
            uid = prefs[Keys.UID] ?: "",
            nickname = prefs[Keys.NICKNAME] ?: "好友",
            avatarId = (prefs[Keys.AVATAR_ID] ?: 3).coerceIn(0, 7),
            joinMicEnabled = prefs[Keys.JOIN_MIC] ?: true,
            liveVolume = (prefs[Keys.LIVE_VOLUME] ?: 0.65f).coerceIn(0f, 1f),
            voiceVolume = (prefs[Keys.VOICE_VOLUME] ?: 100).coerceIn(0, 200)
        )
    }

    suspend fun ensureUid(): String {
        val current = context.guaPrefs.data.first()[Keys.UID]
        if (!current.isNullOrBlank()) return current
        val generated = "u_${UUID.randomUUID().toString().replace("-", "").take(8)}"
        context.guaPrefs.edit { it[Keys.UID] = generated }
        return generated
    }

    suspend fun updateNickname(nickname: String) {
        val clean = nickname.trim().take(16)
        if (clean.isNotEmpty()) {
            context.guaPrefs.edit { it[Keys.NICKNAME] = clean }
        }
    }

    suspend fun updateAvatarId(avatarId: Int) {
        context.guaPrefs.edit { it[Keys.AVATAR_ID] = avatarId.coerceIn(0, 7) }
    }

    suspend fun updateJoinMicEnabled(enabled: Boolean) {
        context.guaPrefs.edit { it[Keys.JOIN_MIC] = enabled }
    }

    suspend fun updateLiveVolume(volume: Float) {
        context.guaPrefs.edit { it[Keys.LIVE_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun updateVoiceVolume(volume: Int) {
        context.guaPrefs.edit { it[Keys.VOICE_VOLUME] = volume.coerceIn(0, 200) }
    }
}
