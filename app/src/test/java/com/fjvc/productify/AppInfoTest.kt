package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppInfoTest {

    @Test
    fun playStoreLinks_pointToTheApp() {
        assertThat(AppInfo.playStoreMarketUri("com.fjvc.productify"))
            .isEqualTo("market://details?id=com.fjvc.productify")
        assertThat(AppInfo.playStoreWebUri("com.fjvc.productify"))
            .isEqualTo("https://play.google.com/store/apps/details?id=com.fjvc.productify")
    }

    @Test
    fun sourceCodeLink_isTheGitHubRepository() {
        assertThat(AppInfo.SOURCE_CODE_URL).isEqualTo("https://github.com/Fabio-Costa11/Productify-App")
    }
}
