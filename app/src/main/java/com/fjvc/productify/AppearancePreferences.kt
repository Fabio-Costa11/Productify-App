package com.fjvc.productify

import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import com.google.android.material.color.DynamicColorsOptions

/** Preferências de aspeto que não são o modo claro/escuro (esse fica no [ThemeManager]). */
object AppearancePreferences {

    /** Chave da opção "Cores do sistema (Material You)" em Definições > Aparência. */
    const val KEY_DYNAMIC_COLORS = "pref_dynamic_colors"

    /** Ligada por omissão: quem tem Android 12+ vê logo as cores do seu papel de parede. */
    const val DEFAULT_DYNAMIC_COLORS = true

    /** As cores dinâmicas só existem a partir do Android 12 (API 31). */
    const val MIN_SDK_DYNAMIC_COLORS = 31

    fun isDynamicColorsEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(KEY_DYNAMIC_COLORS, DEFAULT_DYNAMIC_COLORS)

    /** Decide se a app usa as cores do sistema; desligada (ou Android 11 e anterior), usa a paleta da marca. */
    fun shouldUseDynamicColors(prefs: SharedPreferences, sdkInt: Int): Boolean =
        sdkInt >= MIN_SDK_DYNAMIC_COLORS && isDynamicColorsEnabled(prefs)

    /**
     * Opções do DynamicColors: a preferência é lida sempre que uma Activity é criada, por isso basta
     * recriar a Activity depois de mudar a opção. Activities cujo tema não tem a sobreposição de cores
     * dinâmicas (ex.: a invisível do widget) ficam como estão.
     */
    val dynamicColorsOptions: DynamicColorsOptions
        get() = DynamicColorsOptions.Builder()
            .setPrecondition { activity, themeOverlay ->
                themeOverlay != 0 &&
                    isDynamicColorsEnabled(PreferenceManager.getDefaultSharedPreferences(activity))
            }
            .build()
}
