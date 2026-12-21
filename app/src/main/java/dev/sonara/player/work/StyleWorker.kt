package dev.sonara.player.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.sonara.player.data.classifier.StyleClassifier
import dev.sonara.player.data.model.AudioFeatureModel
import dev.sonara.player.data.repository.MusicRepository

/** Classifies untagged tracks once and stores the result locally for library grouping and ranking. */
@HiltWorker
class StyleWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: MusicRepository,
    private val classifier: StyleClassifier,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        repository.songsNeedingStyle().chunked(BATCH_SIZE).forEach { batch ->
            val features = batch.map { song ->
                val prediction = classifier.predict(song)
                AudioFeatureModel(
                    songId = song.id,
                    label = prediction.label,
                    confidence = prediction.confidence,
                    embedding = prediction.embedding,
                    energy = prediction.energy,
                    tempo = prediction.tempo,
                )
            }
            repository.saveAudioFeatures(features)
        }
        Result.success()
    } catch (t: Throwable) {
        Result.retry()
    }

    private companion object {
        const val BATCH_SIZE = 50
    }
}
