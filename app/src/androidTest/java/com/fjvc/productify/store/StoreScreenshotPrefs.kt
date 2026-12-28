package com.fjvc.productify.store

import android.content.Context
import androidx.preference.PreferenceManager
import com.fjvc.productify.AppearancePreferences
import com.fjvc.productify.OnboardingPreferences

/** Preferências fixadas antes das capturas da loja, para o resultado não depender do estado do dispositivo. */
object StoreScreenshotPrefs {
    fun prepare(context: Context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            // Sem o ecrã de boas-vindas por cima da MainActivity.
            .putBoolean(OnboardingPreferences.KEY_ONBOARDING_DONE, true)
            // Paleta da marca, e não as cores do papel de parede do emulador (Android 12+).
            .putBoolean(AppearancePreferences.KEY_DYNAMIC_COLORS, false)
            .commit()
    }
}
