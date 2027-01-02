package dev.sonara.player.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import androidx.hilt.work.HiltWorker
import dev.sonara.player.data.indexer.FolderIndexer

/** Background folder scan; the UI enqueues this as unique work named "sonara_index". */
@HiltWorker
class IndexWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val indexer: FolderIndexer,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        val result = indexer.index()
        LoudnessWorker.enqueue(applicationContext)
        setProgressAsync(
            Data.Builder()
                .putInt(KEY_DISCOVERED, result.discovered)
                .build(),
        )
        Result.success(
            Data.Builder()
                .putInt(KEY_INSERTED, result.inserted)
                .putInt(KEY_SKIPPED, result.skipped)
                .build(),
        )
    } catch (t: Throwable) {
        Result.failure()
    }

    private companion object {
        const val KEY_DISCOVERED = "discovered"
        const val KEY_INSERTED = "inserted"
        const val KEY_SKIPPED = "skipped"
    }
}
