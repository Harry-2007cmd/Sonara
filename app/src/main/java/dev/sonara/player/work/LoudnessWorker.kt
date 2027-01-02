package dev.sonara.player.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.sonara.player.audio.EbuR128
import dev.sonara.player.data.db.LoudnessDao
import dev.sonara.player.data.db.MissingLoudness
import dev.sonara.player.data.db.TrackLoudnessEntity
import dev.sonara.player.data.loudness.LoudnessAnalyzer
import dev.sonara.player.data.loudness.LoudnessTagReader
import kotlinx.coroutines.CancellationException

/**
 * Measures tracks that have no loudness row yet: tag-first, then an EBU R128 decode.
 * Each result is stored immediately so a stopped run resumes where it left off.
 */
@HiltWorker
class LoudnessWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val loudnessDao: LoudnessDao,
    private val tagReader: LoudnessTagReader,
    private val analyzer: LoudnessAnalyzer,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        while (!isStopped) {
            val batch = loudnessDao.songsMissing(BATCH_SIZE)
            if (batch.isEmpty()) return Result.success()
            for (song in batch) {
                if (isStopped) return Result.retry()
                loudnessDao.upsert(measure(song))
            }
        }
        return Result.retry()
    }

    private suspend fun measure(song: MissingLoudness): TrackLoudnessEntity {
        val now = System.currentTimeMillis()
        val tag = try {
            tagReader.read(song.uri)
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            null
        }
        if (tag != null) {
            return TrackLoudnessEntity(
                songId = song.songId,
                gainDb = tag.gainDb,
                peakDb = tag.peakDb,
                source = TrackLoudnessEntity.SOURCE_TAG,
                updatedAt = now,
            )
        }

        val measurement = try {
            analyzer.analyze(song.uri)
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            null
        }
        return if (measurement != null) {
            TrackLoudnessEntity(
                songId = song.songId,
                gainDb = EbuR128.analysisGainDb(measurement.integratedLufs),
                peakDb = measurement.peakDb,
                source = TrackLoudnessEntity.SOURCE_ANALYSIS,
                updatedAt = now,
            )
        } else {
            TrackLoudnessEntity(
                songId = song.songId,
                gainDb = 0f,
                peakDb = null,
                source = TrackLoudnessEntity.SOURCE_UNAVAILABLE,
                updatedAt = now,
            )
        }
    }

    companion object {
        const val WORK_NAME = "sonara_loudness"
        private const val BATCH_SIZE = 25

        fun request(): OneTimeWorkRequest = OneTimeWorkRequestBuilder<LoudnessWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiresCharging(true)
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()

        fun enqueue(context: Context) {
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request())
        }
    }
}
