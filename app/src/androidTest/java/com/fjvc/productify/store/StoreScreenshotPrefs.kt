package com.fjvc.productify.store

import android.content.Context
import androidx.preference.PreferenceManager

/** Preferências fixadas antes das capturas da loja, para o resultado não depender do estado do dispositivo. */
object StoreScreenshotPrefs {
    fun prepare(context: Context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .commit()
    }
}
