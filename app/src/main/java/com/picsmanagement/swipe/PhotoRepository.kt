package com.picsmanagement.swipe

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One picture on the phone. [uri] is what we use to display, trash or move it.
 * [folder] is its location relative to storage, e.g. "DCIM/Camera/" or "Pictures/Music/".
 */
data class Photo(val id: Long, val uri: Uri, val folder: String)

/** A folder pictures can be moved into. [path] looks like "Pictures/Music/". */
data class Folder(val path: String, val count: Int) {
    val name: String get() = folderName(path)
}

/** A folder as seen in the FOLDERS tab: how many photos, how many still to review, and a cover. */
data class FolderSummary(val path: String, val total: Int, val remaining: Int, val cover: Photo) {
    val name: String get() = folderName(path)
}

fun folderName(path: String): String = path.trimEnd('/').substringAfterLast('/').ifEmpty { "Storage root" }

/** Android only lets apps put pictures under these top-level folders. */
fun isPictureFolder(path: String): Boolean = path.startsWith("DCIM/") || path.startsWith("Pictures/")

/** Turns what the user typed into a safe folder path under Pictures/, or null if nothing usable is left. */
fun newFolderPath(typedName: String): String? {
    val clean = typedName.replace(Regex("""[/\\:*?"<>|]"""), "").trim().take(50)
    return if (clean.isEmpty() || clean.startsWith(".")) null else "Pictures/$clean/"
}

/** Reads and moves pictures through MediaStore (Android's index of all media files). */
class PhotoRepository(private val resolver: ContentResolver) {

    /** All pictures, newest first. Runs on a background thread so the UI never freezes. */
    suspend fun loadPhotos(): List<Photo> = withContext(Dispatchers.IO) {
        // VOLUME_EXTERNAL = internal storage + SD card. Trashed items are excluded automatically.
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.RELATIVE_PATH)
        val sortOrder =
            "${MediaStore.Images.Media.DATE_TAKEN} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"

        buildList {
            resolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    add(Photo(id, ContentUris.withAppendedId(collection, id), cursor.getString(pathColumn) ?: ""))
                }
            }
        }
    }

    /**
     * Puts the picture into [folderPath]. The app must already have write access to it
     * (granted by the user through MediaStore.createWriteRequest).
     *
     * First tries a real move. Android refuses to move files out of another app's private
     * folder (e.g. WhatsApp's "Android/media/com.whatsapp/..."): then we copy the file instead,
     * and the caller sends the original to the trash.
     */
    suspend fun move(photo: Photo, folderPath: String): MoveOutcome = withContext(Dispatchers.IO) {
        val values = ContentValues().apply { put(MediaStore.Images.Media.RELATIVE_PATH, folderPath) }
        try {
            if (resolver.update(photo.uri, values, null, null) > 0) return@withContext MoveOutcome.Moved
        } catch (e: Exception) {
            Log.w(TAG, "Move refused for ${photo.uri}, copying instead: ${e.message}")
        }
        copy(photo, folderPath)?.let { MoveOutcome.Copied(it) } ?: MoveOutcome.Failed
    }

    /** Copies the picture's bytes into a new file in [folderPath]. Returns the new photo, or null. */
    private fun copy(photo: Photo, folderPath: String): Photo? {
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        var newUri: Uri? = null
        return try {
            // Same name, type and date as the original, so it sorts at the same place.
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.RELATIVE_PATH, folderPath)
                put(MediaStore.Images.Media.IS_PENDING, 1) // hidden from other apps until fully written
            }
            resolver.query(
                photo.uri,
                arrayOf(
                    MediaStore.Images.Media.DISPLAY_NAME,
                    MediaStore.Images.Media.MIME_TYPE,
                    MediaStore.Images.Media.DATE_TAKEN,
                ),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    values.put(MediaStore.Images.Media.DISPLAY_NAME, c.getString(0))
                    values.put(MediaStore.Images.Media.MIME_TYPE, c.getString(1))
                    if (!c.isNull(2)) values.put(MediaStore.Images.Media.DATE_TAKEN, c.getLong(2))
                }
            }

            newUri = resolver.insert(collection, values) ?: return null
            resolver.openInputStream(photo.uri).use { input ->
                resolver.openOutputStream(newUri).use { output ->
                    requireNotNull(input).copyTo(requireNotNull(output))
                }
            }
            resolver.update(newUri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            Photo(ContentUris.parseId(newUri), newUri, folderPath)
        } catch (e: Exception) {
            Log.w(TAG, "Copy failed for ${photo.uri}: ${e.message}")
            // Remove the half-written file, if any.
            newUri?.let { uri ->
                try {
                    resolver.delete(uri, null, null)
                } catch (_: Exception) {
                }
            }
            null
        }
    }

    private companion object {
        const val TAG = "PhotoRepository"
    }
}

/** What happened when putting a picture into a folder. */
sealed interface MoveOutcome {
    data object Moved : MoveOutcome

    /** Copied into the folder; the original still exists and should be trashed. */
    data class Copied(val copy: Photo) : MoveOutcome
    data object Failed : MoveOutcome
}
