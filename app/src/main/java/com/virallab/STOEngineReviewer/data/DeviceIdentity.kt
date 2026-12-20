package com.virallab.STOEngineReviewer.data

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.util.UUID

object DeviceIdentity {

    private const val PREFS = "device_identity"
    private const val FALLBACK_ID = "fallback_id"

    @SuppressLint("HardwareIds")
    fun get(context: Context): String {
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        )
        if (!androidId.isNullOrBlank()) return androidId

        // Extremely rare fallback when ANDROID_ID is unavailable.
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(FALLBACK_ID, null)
            ?: UUID.randomUUID().toString().also {
                prefs.edit().putString(FALLBACK_ID, it).apply()
            }
    }
}
