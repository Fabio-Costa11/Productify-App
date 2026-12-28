package com.fjvc.productify

import android.content.SharedPreferences

/** Guarda se o ecrã de boas-vindas já foi visto e decide se deve aparecer. */
object OnboardingPreferences {

    /** true depois de o utilizador acabar ou saltar o ecrã de boas-vindas. */
    const val KEY_ONBOARDING_DONE = "pref_onboarding_done"

    fun isDone(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_ONBOARDING_DONE, false)

    fun markDone(prefs: SharedPreferences) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
    }

    /**
     * O ecrã só aparece na primeira abertura de uma instalação nova. Quem atualiza de uma versão anterior
     * (a app foi atualizada depois de instalada) já conhece a app e não o vê.
     */
    fun shouldShow(done: Boolean, firstInstallTime: Long, lastUpdateTime: Long): Boolean =
        !done && !isUpdateOfExistingInstall(firstInstallTime, lastUpdateTime)

    /** Numa instalação nova as duas datas são iguais; uma atualização muda só a segunda. */
    fun isUpdateOfExistingInstall(firstInstallTime: Long, lastUpdateTime: Long): Boolean =
        lastUpdateTime > firstInstallTime

    /** Na última página o botão diz "Começar" e o "Saltar" desaparece. */
    fun isLastPage(position: Int, pageCount: Int): Boolean = position >= pageCount - 1
}
