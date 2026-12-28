package com.fjvc.productify

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.google.android.material.color.DynamicColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate

@AndroidEntryPoint
class SettingsFragment : PreferenceFragmentCompat(), SharedPreferences.OnSharedPreferenceChangeListener {

    private val historyViewModel: HistoryViewModel by activityViewModels()
    private val backupViewModel: BackupViewModel by viewModels()

    private var importDialog: AlertDialog? = null

    // Storage Access Framework: o utilizador escolhe onde guardar ou que ficheiro abrir; a app não precisa de permissões.
    private val createBackupFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let(backupViewModel::exportBackup)
    }

    private val openBackupFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let(backupViewModel::loadBackup)
    }

    private val createCsvFile = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        uri?.let(backupViewModel::exportTasksCsv)
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences, rootKey)

        val clearHistoryPreference: Preference? = findPreference("pref_clear_history")
        clearHistoryPreference?.setOnPreferenceClickListener {
            showClearHistoryConfirmationDialog()
            true
        }

        findPreference<Preference>(PREF_EXPORT_BACKUP)?.setOnPreferenceClickListener {
            createBackupFile.launch("productify-backup-${LocalDate.now()}.json")
            true
        }
        findPreference<Preference>(PREF_IMPORT_BACKUP)?.setOnPreferenceClickListener {
            // Alguns gestores de ficheiros não dizem que um .json é application/json; a validação trata do resto.
            openBackupFile.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
            true
        }
        findPreference<Preference>(PREF_EXPORT_CSV)?.setOnPreferenceClickListener {
            createCsvFile.launch("productify-tasks-${LocalDate.now()}.csv")
            true
        }

        // A opção só faz sentido onde há cores dinâmicas (Android 12+ e o fabricante suporta).
        findPreference<Preference>(AppearancePreferences.KEY_DYNAMIC_COLORS)?.isVisible =
            DynamicColors.isDynamicColorAvailable()

        setupAboutSection()
    }

    private fun setupAboutSection() {
        findPreference<Preference>(PREF_ABOUT_VERSION)?.apply {
            summary = AppInfo.versionName(requireContext())
            isSelectable = false
            isCopyingEnabled = true
        }
        findPreference<Preference>(PREF_ABOUT_PRIVACY)?.isSelectable = false
        findPreference<Preference>(PREF_ABOUT_SOURCE)?.setOnPreferenceClickListener {
            if (!openLink(AppInfo.SOURCE_CODE_URL)) showLinkError()
            true
        }
        findPreference<Preference>(PREF_ABOUT_RATE)?.setOnPreferenceClickListener {
            // App da Play Store; se não existir (ex.: telemóvel sem Google), a página no browser.
            val packageName = requireContext().packageName
            if (!openLink(AppInfo.playStoreMarketUri(packageName)) &&
                !openLink(AppInfo.playStoreWebUri(packageName))
            ) {
                showLinkError()
            }
            true
        }
    }

    private fun openLink(uri: String): Boolean = try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }

    private fun showLinkError() {
        Toast.makeText(requireContext(), R.string.about_link_error, Toast.LENGTH_SHORT).show()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        backupViewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { resId ->
                Toast.makeText(requireContext(), resId, Toast.LENGTH_LONG).show()
            }
        }
        backupViewModel.busy.observe(viewLifecycleOwner) { busy ->
            // Enquanto exporta ou importa, as três opções ficam desativadas para não começar outra ao mesmo tempo.
            listOf(PREF_EXPORT_BACKUP, PREF_IMPORT_BACKUP, PREF_EXPORT_CSV).forEach { key ->
                findPreference<Preference>(key)?.isEnabled = !busy
            }
        }
        backupViewModel.pendingImport.observe(viewLifecycleOwner) { backup ->
            importDialog?.dismiss()
            importDialog = backup?.let { showImportConfirmationDialog(it) }
        }
    }

    override fun onDestroyView() {
        // O pedido de confirmação fica no ViewModel; depois de rodar o ecrã, o diálogo volta a aparecer.
        importDialog?.setOnDismissListener(null)
        importDialog?.dismiss()
        importDialog = null
        super.onDestroyView()
    }

    override fun onResume() {
        super.onResume()
        preferenceScreen.sharedPreferences?.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onPause() {
        super.onPause()
        preferenceScreen.sharedPreferences?.unregisterOnSharedPreferenceChangeListener(this)
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?) {
        if (key == "pref_theme_selection") {
            val themePreference = sharedPreferences.getString(key, "system_default")
            ThemeManager.applyTheme(themePreference)
        } else if (key == AppearancePreferences.KEY_DYNAMIC_COLORS) {
            // As cores são aplicadas quando a Activity é criada: recriá-la mostra logo a mudança.
            activity?.recreate()
        }
    }

    private fun showClearHistoryConfirmationDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.clear_history_dialog_title)
            .setMessage(R.string.clear_history_dialog_message)
            .setPositiveButton(R.string.delete) { _, _ ->
                historyViewModel.clearHistory()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showImportConfirmationDialog(backup: BackupFile): AlertDialog {
        val data = backup.data
        val message = getString(
            R.string.backup_import_dialog_message,
            data.tasks.size,
            data.categories.size,
            data.habits.size,
            data.completedTasks.size
        )
        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.backup_import_dialog_title)
            .setMessage(message)
            .setPositiveButton(R.string.backup_import_confirm) { _, _ -> backupViewModel.confirmImport() }
            .setNegativeButton(R.string.cancel, null)
            // Cancelar, tocar fora ou o botão de voltar: o pedido é esquecido.
            .setOnDismissListener { backupViewModel.cancelImport() }
            .show()
    }

    private companion object {
        const val PREF_EXPORT_BACKUP = "pref_export_backup"
        const val PREF_IMPORT_BACKUP = "pref_import_backup"
        const val PREF_EXPORT_CSV = "pref_export_csv"
        const val PREF_ABOUT_VERSION = "pref_about_version"
        const val PREF_ABOUT_PRIVACY = "pref_about_privacy"
        const val PREF_ABOUT_SOURCE = "pref_about_source"
        const val PREF_ABOUT_RATE = "pref_about_rate"
    }
}
