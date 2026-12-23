package com.example.phonecontrol

import android.content.Context

object PhoneControlConsentPrefs {
    private const val PREFS_NAME = "itachi_direct_phone_control"
    private const val KEY_ACCEPTED = "consent_accepted"
    private const val KEY_VERSION = "consent_version"
    private const val KEY_TIMESTAMP = "consent_timestamp_ms"

    fun isConsentAccepted(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ACCEPTED, false) &&
            prefs.getInt(KEY_VERSION, 0) == PhoneControlSafety.CONSENT_VERSION
    }

    fun getConsentTimestampMs(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_TIMESTAMP, 0L)
    }

    fun acceptConsent(context: Context): Long {
        val now = System.currentTimeMillis()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ACCEPTED, true)
            .putInt(KEY_VERSION, PhoneControlSafety.CONSENT_VERSION)
            .putLong(KEY_TIMESTAMP, now)
            .apply()
        return now
    }

    fun revokeConsent(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ACCEPTED, false)
            .putInt(KEY_VERSION, 0)
            .putLong(KEY_TIMESTAMP, 0L)
            .apply()
    }
}
