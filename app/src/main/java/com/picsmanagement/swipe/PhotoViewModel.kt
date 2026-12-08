package com.picsmanagement.swipe

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/** What the user decided for one photo. */
sealed interface Action {
    data object Keep : Action
    data object Trash : Action
    data class Move(val folderPath: String) : Action
}

/** A decision the user made. Kept in order so we can undo. */
data class Decision(val photo: Photo, val action: Action)

/**
 * Holds the app's state. A ViewModel survives screen rotation, so decisions are not lost
 * when the phone turns.
 */
class PhotoViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = PhotoRepository(app.contentResolver)

    var hasLoaded by mutableStateOf(false)
        private set

    /** Every photo on the phone (that we can see), newest first. */
    var photos by mutableStateOf<List<Photo>>(emptyList())
        private set

    /** Every decision so far, oldest first. */
    private var history by mutableStateOf<List<Decision>>(emptyList())

    /** Folders created in the app that have no picture in them yet (they exist once a move is applied). */
    private var newFolders by mutableStateOf<List<String>>(emptyList())

    /** Folders used in this session, most recent first: they go on top of the list. */
    private var recentFolders by mutableStateOf<List<String>>(emptyList())

    /** Photos not decided yet. The first one is the card on screen. */
    val remaining: List<Photo> by derivedStateOf {
        val decided = history.mapTo(HashSet()) { it.photo.id }
        photos.filter { it.id !in decided }
    }

    /** Photos swiped left, waiting for the user to apply. */
    val toTrash: List<Photo> by derivedStateOf {
        history.filter { it.action == Action.Trash }.map { it.photo }
    }

    /** Photos filed into a folder, waiting for the user to apply. */
    val toMove: List<Pair<Photo, String>> by derivedStateOf {
        history.mapNotNull { d -> (d.action as? Action.Move)?.let { d.photo to it.folderPath } }
    }

    /** Folders you can move pictures into: recently used first, then alphabetical. */
    val folders: List<Folder> by derivedStateOf {
        val counts = photos.filter { isPictureFolder(it.folder) }.groupingBy { it.folder }.eachCount()
        val all = (counts.keys + newFolders).distinct().map { Folder(it, counts[it] ?: 0) }
        val recent = recentFolders.mapNotNull { path -> all.find { it.path == path } }
        recent + (all - recent.toSet()).sortedBy { it.name.lowercase() }
    }

    /** Every folder that has photos, most recently used first (photos are newest first). */
    val folderSummaries: List<FolderSummary> by derivedStateOf {
        val left = remaining.groupingBy { it.folder }.eachCount()
        photos.groupBy { it.folder }.map { (path, list) ->
            FolderSummary(path, total = list.size, remaining = left[path] ?: 0, cover = list.first())
        }
    }

    val reviewedCount: Int get() = history.size
    val canUndo: Boolean get() = history.isNotEmpty()

    /** (Re)reads the photo list. Decisions already made are kept. */
    fun load() {
        viewModelScope.launch { reload() }
    }

    private suspend fun reload() {
        val fresh = repository.loadPhotos()
        val ids = fresh.mapTo(HashSet()) { it.id }
        history = history.filter { it.photo.id in ids }
        photos = fresh
        newFolders = newFolders.filter { path -> fresh.none { it.folder == path } }
        hasLoaded = true
    }

    fun keep(photo: Photo) {
        history = history + Decision(photo, Action.Keep)
    }

    fun markForTrash(photo: Photo) {
        history = history + Decision(photo, Action.Trash)
    }

    fun markForMove(photo: Photo, folderPath: String) {
        history = history + Decision(photo, Action.Move(folderPath))
        recentFolders = listOf(folderPath) + (recentFolders - folderPath)
    }

    /** Adds a folder to the list. Returns its path, or null if the name is not usable. */
    fun createFolder(typedName: String): String? {
        val path = newFolderPath(typedName) ?: return null
        if (folders.none { it.path == path }) newFolders = newFolders + path
        return path
    }

    fun undo() {
        history = history.dropLast(1)
    }

    /** Called after Android confirmed the photos are in the trash. */
    fun onTrashed(trashed: List<Photo>) {
        val ids = trashed.mapTo(HashSet()) { it.id }
        photos = photos.filterNot { it.id in ids }
        history = history.filterNot { it.photo.id in ids }
    }

    /** Result of [applyMoves], for the message shown to the user. */
    data class MoveReport(val moved: Int, val copied: Int, val failed: Int)

    /**
     * Moves the files, after the user granted write access. Moved photos count as kept.
     * Photos that could only be copied: the copy counts as kept, the original goes to the trash list.
     */
    suspend fun applyMoves(moves: List<Pair<Photo, String>>): MoveReport {
        val moved = HashSet<Long>()
        val copies = HashMap<Long, Photo>() // original id -> copy
        for ((photo, folder) in moves) {
            when (val outcome = repository.move(photo, folder)) {
                MoveOutcome.Moved -> moved += photo.id
                is MoveOutcome.Copied -> copies[photo.id] = outcome.copy
                MoveOutcome.Failed -> Unit // stays queued, APPLY can retry
            }
        }
        history = history.flatMap { d ->
            when {
                d.action !is Action.Move -> listOf(d)
                // Done moves become plain "keep" decisions so they are not applied twice.
                d.photo.id in moved -> listOf(d.copy(action = Action.Keep))
                d.photo.id in copies -> listOf(
                    d.copy(action = Action.Trash),               // original: to the trash
                    Decision(copies.getValue(d.photo.id), Action.Keep), // copy: already sorted
                )
                else -> listOf(d)
            }
        }
        reload() // folders and counts changed
        return MoveReport(moved.size, copies.size, moves.size - moved.size - copies.size)
    }
}
