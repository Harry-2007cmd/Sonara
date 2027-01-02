package dev.sonara.player.data.recommendation

import dev.sonara.player.data.classifier.StyleClassifier
import dev.sonara.player.data.model.AudioFeatureModel
import dev.sonara.player.data.model.PlayEventModel
import dev.sonara.player.data.model.Song
import dev.sonara.player.data.prefs.AppPrefs
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Local recommender. It builds a listening profile from Room play events, hashes song metadata
 * into compact embeddings, and re-ranks the local library with DataStore-controlled weights.
 * Everything runs on the device; there are no network calls or cloud services.
 */
@Singleton
class OnDeviceRecommender @Inject constructor(
    private val classifier: StyleClassifier,
) {
    data class BecauseSection(
        val seed: Song,
        val style: String,
        val songs: List<Song>,
    )

    data class Sections(
        val forYou: List<Song> = emptyList(),
        val becauseYouPlayed: BecauseSection? = null,
        val nextUp: List<Song> = emptyList(),
        val styles: List<String> = emptyList(),
    )

    fun rank(
        songs: List<Song>,
        events: List<PlayEventModel>,
        features: List<AudioFeatureModel>,
        prefs: AppPrefs,
        limit: Int = 8,
    ): Sections {
        val playable = songs.filter { it.isPlayable }
        if (playable.isEmpty()) return Sections()

        val featureById = features.associateBy { it.songId }
        val songById = playable.associateBy { it.id }
        val weights = DEFAULT_WEIGHTS + prefs.rerankWeights.mapValues { (_, value) -> value.coerceIn(0f, 2f) }
        // When AI is off, keep cold-start browsing but do not learn from history.
        val effectiveEvents = if (prefs.aiEnabled) events else emptyList()
        val hasHistory = effectiveEvents.isNotEmpty()
        val preferredStyles = prefs.preferredStyles.map { it.lowercase() }.toSet()
        val now = System.currentTimeMillis()

        val profile = FloatArray(classifier.embeddingOf(playable.first()).size)
        val styleScores = mutableMapOf<String, Float>()
        val playCounts = mutableMapOf<Long, Int>()
        var strongestEvent: Pair<PlayEventModel, Float>? = null

        effectiveEvents.forEach { event ->
            val song = songById[event.songId] ?: return@forEach
            val ageHours = ((now - event.timestamp).coerceAtLeast(0L) / 3_600_000L).toFloat()
            val recency = exp(-ageHours / 72f)
            val action = when (event.type) {
                "complete" -> 1.6f
                "skip" -> -0.7f
                else -> 0.45f
            }
            val ratioBoost = if (event.type == "complete") 1f else event.completionRatio.coerceIn(0f, 1f)
            val weight = action * recency * (0.6f + 0.4f * ratioBoost)
            addEmbedding(profile, embeddingOf(song, featureById), weight)

            val style = styleOf(song, featureById)
            styleScores[style] = (styleScores[style] ?: 0f) + weight
            if (event.type != "skip") {
                playCounts[song.id] = (playCounts[song.id] ?: 0) + 1
            }
            val strongest = strongestEvent
            if (event.type == "complete" && (strongest == null || weight > strongest.second)) {
                strongestEvent = event to weight
            }
        }
        normalize(profile)
        val profileBytes = ByteArray(profile.size) { index ->
            ((profile[index].coerceIn(-1f, 1f) * 127f) + 128).toInt().toByte()
        }

        val maxStyle = styleScores.values.maxOfOrNull { abs(it) }?.coerceAtLeast(1f) ?: 1f
        val maxPlay = playCounts.values.maxOrNull()?.coerceAtLeast(1) ?: 1
        val minDate = playable.minOf { it.dateAdded }
        val dateSpan = (playable.maxOf { it.dateAdded } - minDate).coerceAtLeast(1L)

        val ranked = playable
            .map { song ->
                val style = styleOf(song, featureById)
                val similarity = cosine(profileBytes, embeddingOf(song, featureById)) * weights.getValue("similarity")
                val styleAffinity = ((styleScores[style] ?: 0f) / maxStyle).coerceAtLeast(0f) * weights.getValue("style")
                val popularity = (playCounts[song.id] ?: 0).toFloat() / maxPlay * weights.getValue("popularity")
                val freshness = (song.dateAdded - minDate).toFloat() / dateSpan * weights.getValue("freshness")
                val discovery = jitter(song.fingerprint) * weights.getValue("discovery")
                // Explicit onboarding picks seed the very first ranking, including when AI learning is off.
                val preferredBoost = if (!hasHistory && style.lowercase() in preferredStyles) {
                    PREFERRED_STYLE_BOOST
                } else {
                    0f
                }
                song to (similarity + styleAffinity + popularity + freshness + discovery + preferredBoost)
            }
            .sortedByDescending { it.second }
            .map { it.first }

        val forYou = diversify(ranked, limit)
        val forYouIds = forYou.map(Song::id).toHashSet()
        val nextUp = diversify(ranked.filterNot { it.id in forYouIds }, limit)
        val seedSong = strongestEvent?.let { songById[it.first.songId] }
        val seedStyle = seedSong?.let { styleOf(it, featureById) }
        val because = if (seedSong != null && seedStyle != null) {
            val seedEmbedding = embeddingOf(seedSong, featureById)
            val similar = playable
                .filter { it.id != seedSong.id && styleOf(it, featureById) == seedStyle }
                .sortedByDescending { cosine(seedEmbedding, embeddingOf(it, featureById)) }
                .take(limit)
            if (similar.isEmpty()) null else BecauseSection(seedSong, seedStyle, similar)
        } else {
            null
        }

        val styles = if (styleScores.isNotEmpty()) {
            styleScores.entries.sortedByDescending { it.value }.take(5).map { it.key }
        } else {
            playable.groupingBy { styleOf(it, featureById) }.eachCount().entries
                .sortedByDescending { it.value }.take(5).map { it.key }
        }

        return Sections(forYou, because, nextUp, styles)
    }

    private fun embeddingOf(song: Song, features: Map<Long, AudioFeatureModel>): ByteArray =
        features[song.id]?.embedding?.takeIf { it.isNotEmpty() } ?: classifier.embeddingOf(song)

    private fun styleOf(song: Song, features: Map<Long, AudioFeatureModel>): String =
        song.genre.takeIf { it.isNotBlank() }
            ?: features[song.id]?.label?.takeIf { it.isNotBlank() }
            ?: "Other"

    private fun addEmbedding(target: FloatArray, embedding: ByteArray, weight: Float) {
        if (target.size != embedding.size) return
        for (i in embedding.indices) {
            target[i] += ((embedding[i].toInt() and 0xFF) - 128) / 128f * weight
        }
    }

    private fun normalize(vector: FloatArray) {
        val norm = sqrt(vector.sumOf { (it * it).toDouble() }).toFloat()
        if (norm == 0f) return
        for (i in vector.indices) vector[i] /= norm
    }

    private fun cosine(left: ByteArray, right: ByteArray): Float {
        if (left.size != right.size || left.isEmpty()) return 0f
        var dot = 0f
        var leftNorm = 0f
        var rightNorm = 0f
        for (i in left.indices) {
            val a = ((left[i].toInt() and 0xFF) - 128) / 128f
            val b = ((right[i].toInt() and 0xFF) - 128) / 128f
            dot += a * b
            leftNorm += a * a
            rightNorm += b * b
        }
        val denominator = sqrt(leftNorm * rightNorm)
        return if (denominator == 0f) 0f else (dot / denominator).coerceIn(-1f, 1f)
    }

    private fun diversify(songs: List<Song>, limit: Int): List<Song> {
        val result = ArrayList<Song>(limit)
        val artists = mutableMapOf<String, Int>()
        val styles = mutableMapOf<String, Int>()
        val seen = HashSet<Long>()
        for (song in songs) {
            if (result.size >= limit) break
            if (!seen.add(song.id)) continue
            val artist = song.artist.ifBlank { "Unknown Artist" }
            val style = song.genre.ifBlank { "Other" }
            if ((artists[artist] ?: 0) >= 2 || (styles[style] ?: 0) >= 3) continue
            result += song
            artists[artist] = (artists[artist] ?: 0) + 1
            styles[style] = (styles[style] ?: 0) + 1
        }
        if (result.size < limit) {
            songs.forEach { song ->
                if (result.size >= limit) return@forEach
                if (seen.add(song.id)) result += song
            }
        }
        return result
    }

    private fun jitter(value: String): Float = ((hash(value) ushr 8) % 1000) / 1000f

    private fun hash(value: String): Long {
        var result = 1469598103934665603L
        for (byte in value.toByteArray(Charsets.UTF_8)) {
            result = (result xor (byte.toLong() and 0xFF)) * 1099511628211L
        }
        return result
    }

    private fun abs(value: Float): Float = if (value < 0f) -value else value

    private companion object {
        const val PREFERRED_STYLE_BOOST = 1f

        val DEFAULT_WEIGHTS = mapOf(
            "similarity" to 1.0f,
            "style" to 0.8f,
            "popularity" to 0.4f,
            "freshness" to 0.2f,
            "discovery" to 0.15f,
        )
    }
}
