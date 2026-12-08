package com.picsmanagement.swipe

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One picture on the phone. [uri] is what we use to display it and to trash it. */
data class Photo(val id: Long, val uri: Uri)

/** Reads the phone's picture list from MediaStore (Android's index of all media files). */
class PhotoRepository(private val resolver: ContentResolver) {

    /** All pictures, newest first. Runs on a background thread so the UI never freezes. */
    suspend fun loadPhotos(): List<Photo> = withContext(Dispatchers.IO) {
        // VOLUME_EXTERNAL = internal storage + SD card. Trashed items are excluded automatically.
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(MediaStore.Images.Media._ID)
        val sortOrder =
            "${MediaStore.Images.Media.DATE_TAKEN} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"

        buildList {
            resolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    add(Photo(id, ContentUris.withAppendedId(collection, id)))
                }
            }
        }
    }
}
