package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OnboardingPreferencesTest {

    private val installedAt = 1_766_000_000_000L

    @Test
    fun newInstall_notDone_showsOnboarding() {
        assertThat(OnboardingPreferences.shouldShow(done = false, installedAt, installedAt)).isTrue()
    }

    @Test
    fun alreadyDone_doesNotShow() {
        assertThat(OnboardingPreferences.shouldShow(done = true, installedAt, installedAt)).isFalse()
    }

    @Test
    fun updateFromOlderVersion_doesNotShow() {
        val updatedAt = installedAt + 30L * 24 * 60 * 60 * 1000
        assertThat(OnboardingPreferences.isUpdateOfExistingInstall(installedAt, updatedAt)).isTrue()
        assertThat(OnboardingPreferences.shouldShow(done = false, installedAt, updatedAt)).isFalse()
    }

    @Test
    fun preference_startsNotDone_andMarkDonePersists() {
        val prefs = FakeSharedPreferences()
        assertThat(OnboardingPreferences.isDone(prefs)).isFalse()

        OnboardingPreferences.markDone(prefs)

        assertThat(OnboardingPreferences.isDone(prefs)).isTrue()
        assertThat(prefs.getBoolean("pref_onboarding_done", false)).isTrue()
    }

    @Test
    fun lastPage_isOnlyTheFinalPosition() {
        assertThat(OnboardingPreferences.isLastPage(0, 3)).isFalse()
        assertThat(OnboardingPreferences.isLastPage(1, 3)).isFalse()
        assertThat(OnboardingPreferences.isLastPage(2, 3)).isTrue()
    }
}
