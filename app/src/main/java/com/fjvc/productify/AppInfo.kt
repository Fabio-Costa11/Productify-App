package com.fjvc.productify

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build

/** Informação da própria app (versão, datas de instalação) e ligações para fora. */
object AppInfo {

    const val SOURCE_CODE_URL = "https://github.com/Fabio-Costa11/Productify-App"

    /** Abre a página da app na Play Store (app da loja). */
    fun playStoreMarketUri(packageName: String): String = "market://details?id=$packageName"

    /** A mesma página no browser, para quando não há app da Play Store. */
    fun playStoreWebUri(packageName: String): String =
        "https://play.google.com/store/apps/details?id=$packageName"

    fun packageInfo(context: Context): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            legacyPackageInfo(context)
        }

    @Suppress("DEPRECATION")
    private fun legacyPackageInfo(context: Context): PackageInfo =
        context.packageManager.getPackageInfo(context.packageName, 0)

    fun versionName(context: Context): String = packageInfo(context).versionName.orEmpty()
}
