package com.picsmanagement.swipe

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/** A swipe the user made. Kept in order so we can undo. */
data class Decision(val photo: Photo, val trash: Boolean)

/**
 * Holds the app's state. A ViewModel survives screen rotation, so swipes are not lost
 * when the phone turns.
 */
class PhotoViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = PhotoRepository(app.contentResolver)

    var hasLoaded by mutableStateOf(false)
        private set

    /** Every photo on the phone (that we can see), newest first. */
    var photos by mutableStateOf<List<Photo>>(emptyList())
        private set

    /** Every swipe so far, oldest first. */
    private var history by mutableStateOf<List<Decision>>(emptyList())

    /** Photos not swiped yet. The first one is the card on screen. */
    val remaining: List<Photo> by derivedStateOf {
        val decided = history.mapTo(HashSet()) { it.photo.id }
        photos.filter { it.id !in decided }
    }

    /** Photos swiped left, waiting for the user to confirm the trash. */
    val toTrash: List<Photo> by derivedStateOf {
        history.filter { it.trash }.map { it.photo }
    }

    val reviewedCount: Int get() = history.size
    val canUndo: Boolean get() = history.isNotEmpty()

    /** (Re)reads the photo list. Swipes already made are kept. */
    fun load() {
        viewModelScope.launch {
            val fresh = repository.loadPhotos()
            val ids = fresh.mapTo(HashSet()) { it.id }
            history = history.filter { it.photo.id in ids }
            photos = fresh
            hasLoaded = true
        }
    }

    fun keep(photo: Photo) {
        history = history + Decision(photo, trash = false)
    }

    fun markForTrash(photo: Photo) {
        history = history + Decision(photo, trash = true)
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
}
