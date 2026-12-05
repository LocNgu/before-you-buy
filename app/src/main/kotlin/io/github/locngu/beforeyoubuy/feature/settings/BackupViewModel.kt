package io.github.locngu.beforeyoubuy.feature.settings

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.locngu.beforeyoubuy.core.domain.backup.BackupInspection
import io.github.locngu.beforeyoubuy.core.domain.backup.BackupPreview
import io.github.locngu.beforeyoubuy.core.domain.backup.BackupProblem
import io.github.locngu.beforeyoubuy.core.domain.backup.BackupRepository
import io.github.locngu.beforeyoubuy.core.domain.backup.StagedBackup
import io.github.locngu.beforeyoubuy.notifications.Notifier
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Qualifier
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Where a backup goes to and comes from: the files the user picked with the system's file pickers (no permission).
 * Every call may block (a cloud provider downloads or uploads), so callers use [BackupIo].
 */
interface BackupStreams {
    fun openOutput(target: String): OutputStream?

    fun openInput(source: String): InputStream?

    /** Removes a file that a failed export left behind; best effort. */
    fun delete(target: String)
}

internal class ContentResolverBackupStreams(private val context: Context) : BackupStreams {
    override fun openOutput(target: String): OutputStream? =
        context.contentResolver.openOutputStream(target.toUri(), "wt")

    override fun openInput(source: String): InputStream? = context.contentResolver.openInputStream(source.toUri())

    override fun delete(target: String) {
        runCatching { DocumentsContract.deleteDocument(context.contentResolver, target.toUri()) }
    }
}

/** The dispatcher the picked files are opened, written, read and closed on: never the main thread. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BackupIo

@Module
@InstallIn(SingletonComponent::class)
internal object BackupStreamsModule {
    @Provides
    fun provideBackupStreams(@ApplicationContext context: Context): BackupStreams =
        ContentResolverBackupStreams(context)

    @Provides
    @BackupIo
    fun provideBackupIo(): CoroutineDispatcher = Dispatchers.IO
}

/** What the backup rows of Settings show (brief §9, ADR-0055). */
sealed interface BackupUiState {
    data object Idle : BackupUiState

    /** Reading or writing a file; the rows are off so a second tap does nothing. */
    data object Working : BackupUiState

    /**
     * A readable backup was picked: show what it holds and ask before it replaces everything. [exportedOn] is the
     * day it was exported, in the injected clock's zone.
     */
    data class Preview(val preview: BackupPreview, val exportedOn: LocalDate) : BackupUiState
}

/** One-off messages of the backup flow, shown as a snackbar. */
sealed interface BackupEvent {
    data object Exported : BackupEvent

    data object ExportFailed : BackupEvent

    data class ImportRejected(val problem: BackupProblem) : BackupEvent

    /** The file couldn't be read (the picker's file went away). */
    data object ImportUnreadable : BackupEvent

    data object Imported : BackupEvent

    data object ImportFailed : BackupEvent
}

/**
 * Export and import (#27, ADR-0055). Export writes to the file picked with `CreateDocument`; import reads the picked
 * file completely and checks it ([BackupRepository.inspect]), shows [BackupUiState.Preview] and replaces the data only
 * after [confirmReplace]. Until then nothing in the app changes. A confirmed restore finishes even if Settings is left
 * meanwhile, and then removes the shown notifications, which name items by an id that may now be another item.
 */
@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backups: BackupRepository,
    private val streams: BackupStreams,
    private val notifier: Notifier,
    private val clock: Clock,
    @param:BackupIo private val io: CoroutineDispatcher
) : ViewModel() {
    private val _uiState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)
    val uiState: StateFlow<BackupUiState> = _uiState

    private val events = Channel<BackupEvent>(Channel.BUFFERED)
    val backupEvents: Flow<BackupEvent> = events.receiveAsFlow()

    private var staged: StagedBackup? = null

    /** The name the file picker suggests, e.g. `before-you-buy-2026-11-05.zip`. */
    fun suggestedFileName(): String = "before-you-buy-${clock.instant().atZone(clock.zone).toLocalDate()}.zip"

    fun export(target: Uri?, appVersion: String) {
        if (target == null || _uiState.value != BackupUiState.Idle) return
        _uiState.value = BackupUiState.Working
        viewModelScope.launch {
            var written = false
            val event = try {
                withContext(io) {
                    val out = streams.openOutput(target.toString()) ?: throw IOException("Can't open the file")
                    out.use { backups.export(it, appVersion) }
                    written = true
                }
                BackupEvent.Exported
            } catch (cancelled: CancellationException) {
                // Settings was left: a file cut off half-way would later look like a backup.
                if (!written) withContext(NonCancellable + io) { streams.delete(target.toString()) }
                throw cancelled
            } catch (failed: Exception) {
                withContext(io) { streams.delete(target.toString()) }
                BackupEvent.ExportFailed
            }
            _uiState.value = BackupUiState.Idle
            events.send(event)
        }
    }

    fun startImport(source: Uri?) {
        if (source == null || _uiState.value != BackupUiState.Idle) return
        _uiState.value = BackupUiState.Working
        viewModelScope.launch {
            val result = withContext(io) {
                val input = try {
                    streams.openInput(source.toString())
                } catch (failed: Exception) {
                    null
                }
                input?.use { backups.inspect(it) }
            }
            when (result) {
                null -> {
                    _uiState.value = BackupUiState.Idle
                    events.send(BackupEvent.ImportUnreadable)
                }

                is BackupInspection.Valid -> {
                    staged = result.backup
                    val preview = result.backup.preview
                    _uiState.value = BackupUiState.Preview(preview, preview.exportedAt.atZone(clock.zone).toLocalDate())
                }

                is BackupInspection.Rejected -> {
                    _uiState.value = BackupUiState.Idle
                    events.send(BackupEvent.ImportRejected(result.problem))
                }
            }
        }
    }

    /** The user confirmed "Replace all". */
    fun confirmReplace() {
        val backup = staged ?: return
        if (_uiState.value !is BackupUiState.Preview) return
        // The restore owns the staged files now: onCleared must not delete them while they are being copied.
        staged = null
        _uiState.value = BackupUiState.Working
        viewModelScope.launch {
            // Confirmed is confirmed: leaving Settings meanwhile doesn't cancel the import.
            val restored = withContext(NonCancellable) {
                backup.restore().also { restored ->
                    backup.discard()
                    if (restored) notifier.cancelAll()
                }
            }
            _uiState.value = BackupUiState.Idle
            events.send(if (restored) BackupEvent.Imported else BackupEvent.ImportFailed)
        }
    }

    fun cancelImport() {
        if (_uiState.value !is BackupUiState.Preview) return
        staged?.discard()
        staged = null
        _uiState.value = BackupUiState.Idle
    }

    override fun onCleared() {
        staged?.discard()
    }
}
