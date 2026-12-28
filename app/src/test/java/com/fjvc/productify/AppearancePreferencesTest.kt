package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppearancePreferencesTest {

    @Test
    fun dynamicColors_onByDefault() {
        val prefs = FakeSharedPreferences()
        assertThat(AppearancePreferences.isDynamicColorsEnabled(prefs)).isTrue()
        assertThat(AppearancePreferences.shouldUseDynamicColors(prefs, sdkInt = 31)).isTrue()
    }

    @Test
    fun dynamicColors_turnedOff_usesBrandPalette() {
        val prefs = FakeSharedPreferences()
        prefs.edit().putBoolean(AppearancePreferences.KEY_DYNAMIC_COLORS, false).apply()

        assertThat(AppearancePreferences.isDynamicColorsEnabled(prefs)).isFalse()
        assertThat(AppearancePreferences.shouldUseDynamicColors(prefs, sdkInt = 34)).isFalse()
    }

    @Test
    fun dynamicColors_neverBeforeAndroid12() {
        val prefs = FakeSharedPreferences()
        assertThat(AppearancePreferences.shouldUseDynamicColors(prefs, sdkInt = 30)).isFalse()
        assertThat(AppearancePreferences.shouldUseDynamicColors(prefs, sdkInt = 26)).isFalse()
    }

    @Test
    fun keyMatchesPreferencesXml() {
        assertThat(AppearancePreferences.KEY_DYNAMIC_COLORS).isEqualTo("pref_dynamic_colors")
    }
}
