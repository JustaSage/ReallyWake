package com.justasage.reallywake.ui.onboarding

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight first-run gate. Backed by SharedPreferences so we don't add a
 * DataStore dependency just for one boolean.
 */
object OnboardingPrefs {
    private const val FILE = "rw_prefs"
    private const val KEY_DONE = "onboarding_done"

    private val cache = MutableStateFlow<Boolean?>(null)

    fun observeDone(context: Context): Flow<Boolean?> {
        if (cache.value == null) {
            cache.value = context.applicationContext
                .getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .getBoolean(KEY_DONE, false)
        }
        return cache.asStateFlow()
    }

    fun markDone(context: Context) {
        context.applicationContext
            .getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_DONE, true) }
        cache.value = true
    }
}
