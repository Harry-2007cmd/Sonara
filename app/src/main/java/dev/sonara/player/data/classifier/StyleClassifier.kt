package dev.sonara.player.data.classifier

import dev.sonara.player.data.model.Song
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Tiny on-device classifier for tracks that have no usable genre tag.
 *
 * It derives style/energy from tags, folder names and filename tokens, and produces a stable
 * compact embedding used by the local recommender. No audio leaves the device and no network or
 * external model download is involved.
 */
@Singleton
class StyleClassifier @Inject constructor() {

    data class Prediction(
        val label: String,
        val confidence: Float,
        val embedding: ByteArray,
        val energy: Float,
        val tempo: Float,
    )

    /** Stable embedding used by both the classifier and the recommender. */
    fun embeddingOf(song: Song): ByteArray = buildEmbedding(weightedTokens(song))

    fun predict(song: Song): Prediction {
        val tokens = weightedTokens(song)
        val genre = song.genre.trim().takeIf { it.isNotBlank() }

        val matched = STYLE_KEYWORDS.entries
            .map { (label, keywords) -> label to keywords.sumOf { keyword -> hits(tokens, keyword).toDouble() }.toFloat() }
            .maxByOrNull { it.second }

        val label = genre ?: if ((matched?.second ?: 0f) > 0f) matched!!.first else "Other"
        val confidence = when {
            genre != null -> 0.98f
            (matched?.second ?: 0f) > 0f -> (0.55f + (matched!!.second * 0.08f)).coerceAtMost(0.92f)
            else -> 0.25f
        }

        val energyHint = when {
            hits(tokens, "calm") > 0 || hits(tokens, "soft") > 0 || hits(tokens, "sleep") > 0 -> 0.2f
            hits(tokens, "party") > 0 || hits(tokens, "workout") > 0 || hits(tokens, "rage") > 0 -> 0.9f
            label.equals("Metal", true) || label.equals("Rock", true) -> 0.75f
            label.equals("Ambient", true) || label.equals("Classical", true) -> 0.3f
            else -> 0.25f + ((hash(song.fingerprint) ushr 8) % 1000) / 1400f
        }

        val tempo = 70f + ((hash(song.uri + "tempo") ushr 8) % 1100) / 10f
        return Prediction(
            label = label,
            confidence = confidence.coerceIn(0f, 1f),
            embedding = embeddingOf(song),
            energy = energyHint.coerceIn(0.05f, 0.95f),
            tempo = tempo,
        )
    }

    private fun weightedTokens(song: Song): List<Pair<String, Float>> {
        val result = ArrayList<Pair<String, Float>>()
        fun add(value: String, weight: Float) {
            tokenize(value).forEach { result += it to weight }
        }
        add(song.genre, 2.5f)
        add(song.artist, 1.5f)
        add(song.albumArtist, 1f)
        add(song.album, 0.8f)
        add(song.title, 0.7f)
        add(song.relativePath, 1.2f)
        add(song.folderName, 1.4f)
        return result
    }

    private fun tokenize(value: String): List<String> =
        Regex("[a-z0-9]+")
            .findAll(value.lowercase())
            .map { it.value }
            .toList()

    private fun hits(tokens: List<Pair<String, Float>>, keyword: String): Float =
        tokens.filter { (token, _) -> token == keyword || token.contains(keyword) }
            .sumOf { (_, weight) -> weight.toDouble() }.toFloat()

    private fun buildEmbedding(tokens: List<Pair<String, Float>>): ByteArray {
        val raw = IntArray(EMBEDDING_SIZE)
        tokens.forEach { (token, weight) ->
            raw[bucket(hash(token))] += (weight * 100f).toInt()
            raw[bucket(hash("$token#2"))] += (weight * 45f).toInt()
        }
        val peak = raw.maxOf(::abs).coerceAtLeast(1)
        return ByteArray(EMBEDDING_SIZE) { index ->
            (128 + (raw[index].toFloat() * 120f / peak).toInt()).coerceIn(0, 255).toByte()
        }
    }

    private fun bucket(value: Long): Int = ((value % EMBEDDING_SIZE) + EMBEDDING_SIZE).toInt() % EMBEDDING_SIZE

    private fun hash(value: String): Long {
        var result = 1469598103934665603L
        for (byte in value.toByteArray(Charsets.UTF_8)) {
            result = (result xor (byte.toLong() and 0xFF)) * 1099511628211L
        }
        return result
    }

    companion object {
        private const val EMBEDDING_SIZE = 64

        val KNOWN_STYLES: List<String>
            get() = STYLE_KEYWORDS.keys.toList()

        private val STYLE_KEYWORDS = mapOf(
            "Rock" to listOf("rock", "grunge", "punk", "alternative"),
            "Metal" to listOf("metal", "death", "thrash", "hardcore"),
            "Jazz" to listOf("jazz", "bop", "swing", "bebop"),
            "Hip-Hop" to listOf("hip", "hop", "rap", "trap"),
            "Electronic" to listOf("electronic", "techno", "house", "trance", "dance", "edm"),
            "Classical" to listOf("classical", "orchestra", "symphony", "piano"),
            "Pop" to listOf("pop"),
            "Ambient" to listOf("ambient", "chill", "sleep", "meditation"),
            "Country" to listOf("country", "bluegrass", "folk"),
            "Blues" to listOf("blues", "soul", "r&b"),
            "Reggae" to listOf("reggae", "dub", "ska"),
            "Latin" to listOf("latin", "salsa", "bossa"),
        )
    }
}
