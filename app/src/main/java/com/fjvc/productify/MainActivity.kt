package com.fjvc.productify

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.NavigationUI
import androidx.preference.PreferenceManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.color.DynamicColors
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            // Pode adicionar lógica aqui se precisar de reagir à decisão do utilizador
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        // A chamada ao Splash Screen deve ser feita antes de super.onCreate()
        installSplashScreen()
        // O splash troca o tema da Activity pelo tema da app, por cima das cores dinâmicas aplicadas antes
        // pela Application; voltam a aplicar-se aqui (só se a opção estiver ligada e o Android o permitir).
        DynamicColors.applyToActivityIfAvailable(this, AppearancePreferences.dynamicColorsOptions)

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        useSameSystemBarLayoutOnEveryTab()

        val toolbar: Toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController

        val bottomNavView: BottomNavigationView = findViewById(R.id.bottom_nav_view)
        NavigationUI.setupWithNavController(bottomNavView, navController)
        // Os separadores da barra inferior são destinos de topo: sem seta de voltar.
        appBarConfiguration = AppBarConfiguration(
            setOf(R.id.navigation_tasks, R.id.navigation_habits, R.id.navigation_stats)
        )
        NavigationUI.setupActionBarWithNavController(this, navController, appBarConfiguration)

        // Só na criação inicial (não ao rodar o ecrã). Na primeira abertura, o ecrã de boas-vindas explica
        // e pede a permissão das notificações; nas outras, pede-se aqui como antes.
        if (savedInstanceState == null && !showOnboardingIfNeeded()) {
            askNotificationPermission()
        }
    }

    private val onboardingLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            // "Começar" já pediu a permissão com explicação; se o utilizador saltou, pede-se como antes.
            if (result.resultCode != RESULT_OK) askNotificationPermission()
        }

    /** Abre o ecrã de boas-vindas na primeira abertura de uma instalação nova. Devolve true se o abriu. */
    private fun showOnboardingIfNeeded(): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val done = OnboardingPreferences.isDone(prefs)
        if (done) return false
        val info = AppInfo.packageInfo(this)
        if (!OnboardingPreferences.shouldShow(done, info.firstInstallTime, info.lastUpdateTime)) {
            // Atualização de uma versão anterior: quem já usava a app não vê as boas-vindas.
            OnboardingPreferences.markDone(prefs)
            return false
        }
        onboardingLauncher.launch(Intent(this, OnboardingActivity::class.java))
        return true
    }
    
    /**
     * A barra superior fica à mesma altura em todos os separadores. Antes, só o ecrã Tarefas (CoordinatorLayout
     * com fitsSystemWindows) pedia à janela para se desenhar por baixo da barra de estado; ao mudar para Hábitos
     * ou Estatísticas esse pedido desaparecia com o fragmento e o espaço da barra de estado era descontado duas
     * vezes (pela janela e pelo fitsSystemWindows da raiz), descendo o título. Agora o pedido é da raiz da
     * Activity e vale para todos os destinos; a raiz (fitsSystemWindows) continua a deixar o espaço da barra de
     * estado. No Android 15+ (edge-to-edge obrigatório) a janela já se desenha assim e isto não muda nada.
     */
    @Suppress("DEPRECATION")
    private fun useSameSystemBarLayoutOnEveryTab() {
        val root = findViewById<View>(R.id.main_container)
        root.systemUiVisibility = root.systemUiVisibility or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    }

    override fun onSupportNavigateUp(): Boolean {
        return NavigationUI.navigateUp(navController, appBarConfiguration) || super.onSupportNavigateUp()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_activity_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> {
                navController.navigate(R.id.navigation_settings)
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}