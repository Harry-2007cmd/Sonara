package dev.sonara.player.work

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

/** Keep read/write access to a picked folder across restarts when the provider allows it. */
fun persistFolderAccess(context: Context, uri: Uri) {
    try {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
    } catch (_: SecurityException) {
        try {
            // Some providers only offer read access; playback still works, but deletion will ask to re-import.
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Indexing may still work for this session.
        }
    }
}

/** Scan imported folders in the background, then fill in style tags for untagged tracks. */
fun enqueueLibraryIndex(context: Context) {
    WorkManager.getInstance(context).beginUniqueWork(
        "sonara_index",
        ExistingWorkPolicy.KEEP,
        OneTimeWorkRequestBuilder<IndexWorker>().build(),
    ).then(OneTimeWorkRequestBuilder<StyleWorker>().build())
        .enqueue()
}
