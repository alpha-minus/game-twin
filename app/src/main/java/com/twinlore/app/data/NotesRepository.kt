package com.twinlore.app.data

import com.twinlore.app.data.library.LibraryAutoSaveObserver
import com.twinlore.app.data.local.VaultDao
import com.twinlore.app.data.local.VaultNote
import com.twinlore.app.di.ApplicationScope
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotesRepository @Inject constructor(
    private val dao: VaultDao,
    private val snapshots: LibraryAutoSaveObserver,
    @ApplicationScope private val scope: CoroutineScope,
) {
    // Both windows share pending edits. Only the newest value needs writing
    // when several keystrokes arrive during one Room transaction.
    data class Draft(val note: VaultNote, val failed: Boolean = false)
    private val drafts = MutableStateFlow<Map<String, Draft>>(emptyMap())
    private val writes = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            var snapshot: Job? = null
            for (signal in writes) {
                for ((id, draft) in drafts.value) {
                    if (draft.failed) continue
                    try {
                        dao.saveNote(draft.note)
                        drafts.update { if (it[id] === draft) it - id else it }
                        snapshot?.cancel()
                        snapshot = launch {
                            delay(1200)
                            snapshots.saveAsync()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        drafts.update {
                            if (it[id] === draft) it + (id to draft.copy(failed = true)) else it
                        }
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(id: String): Flow<Draft> = drafts.map { it[id] }.distinctUntilChanged()
        .flatMapLatest { pending ->
            if (pending != null) flowOf(pending)
            else dao.observeNote(id).map { Draft(it ?: VaultNote(id)) }
        }.distinctUntilChanged()

    fun current(id: String) = drafts.value[id]

    fun save(note: VaultNote) {
        drafts.update { it + (note.vaultId to Draft(note)) }
        writes.trySend(Unit)
    }
}
