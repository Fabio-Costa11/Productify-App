package com.fjvc.productify

import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Exportar e importar a cópia de segurança e exportar o CSV, a partir das Definições. */
@HiltViewModel
class BackupViewModel @Inject constructor(
    private val repository: BackupRepository
) : ViewModel() {

    private val _message = MutableLiveData<Event<Int>>()
    /** Mensagem de sucesso ou erro (id de uma string) para mostrar uma vez. */
    val message: LiveData<Event<Int>> get() = _message

    private val _pendingImport = MutableLiveData<BackupFile?>(null)
    /** Cópia lida e válida, à espera de o utilizador confirmar que quer substituir os dados. */
    val pendingImport: LiveData<BackupFile?> get() = _pendingImport

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> get() = _busy

    fun exportBackup(uri: Uri) = runOperation(R.string.backup_export_success, R.string.backup_export_error) {
        repository.exportBackup(uri)
    }

    fun exportTasksCsv(uri: Uri) = runOperation(R.string.csv_export_success, R.string.csv_export_error) {
        repository.exportTasksCsv(uri)
    }

    /** Lê e valida o ficheiro; se for válido, fica em [pendingImport] para o ecrã pedir confirmação. */
    fun loadBackup(uri: Uri) {
        if (_busy.value == true) return
        _busy.value = true
        viewModelScope.launch {
            try {
                _pendingImport.value = repository.readBackup(uri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException.UnsupportedVersion) {
                Log.w(TAG, "Backup from a newer app version", e)
                show(R.string.backup_import_error_version)
            } catch (e: BackupException.Invalid) {
                Log.w(TAG, "Invalid backup file", e)
                show(R.string.backup_import_error_invalid)
            } catch (e: Exception) {
                Log.w(TAG, "Cannot read backup file", e)
                show(R.string.backup_import_error_read)
            } finally {
                _busy.value = false
            }
        }
    }

    fun confirmImport() {
        val backup = _pendingImport.value ?: return
        _pendingImport.value = null
        runOperation(R.string.backup_import_success, R.string.backup_import_error_save) {
            repository.importBackup(backup)
        }
    }

    fun cancelImport() {
        _pendingImport.value = null
    }

    private fun runOperation(@StringRes success: Int, @StringRes error: Int, block: suspend () -> Unit) {
        if (_busy.value == true) return
        _busy.value = true
        viewModelScope.launch {
            try {
                block()
                show(success)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Backup operation failed", e)
                show(error)
            } finally {
                _busy.value = false
            }
        }
    }

    private fun show(@StringRes resId: Int) {
        _message.value = Event(resId)
    }

    private companion object {
        const val TAG = "BackupViewModel"
    }
}
