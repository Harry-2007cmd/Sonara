package dev.sonara.player.ui.wallpaper

import android.content.Context
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.widget.VideoView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import dev.sonara.player.appearance.AppearanceState
import dev.sonara.player.appearance.WallpaperCatalog
import dev.sonara.player.appearance.WallpaperKind
import dev.sonara.player.ui.theme.LocalSonaraThemeStyle
import java.io.File
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Root wallpaper layer rendered behind all app screens. */
@Composable
fun WallpaperBackdrop(appearance: AppearanceState, modifier: Modifier = Modifier) {
    val style = LocalSonaraThemeStyle.current
    val motionEnabled = rememberMotionEnabled()
    val background = MaterialTheme.colorScheme.background
    val id = appearance.effectiveWallpaperId
    val exists = when (id) {
        WallpaperCatalog.CUSTOM_STATIC_ID -> appearance.customStaticPath != null
        WallpaperCatalog.CUSTOM_LIVE_ID -> appearance.customLivePath != null
        else -> true
    }

    Box(modifier = modifier.fillMaxSize().background(background)) {
        if (id != WallpaperCatalog.NONE_ID && exists) {
            when {
                id == WallpaperCatalog.CUSTOM_STATIC_ID -> CustomImageWallpaper(
                    path = appearance.customStaticPath,
                    version = appearance.customStaticVersion,
                )
                id == WallpaperCatalog.CUSTOM_LIVE_ID -> CustomVideoWallpaper(
                    path = appearance.customLivePath,
                    version = appearance.customLiveVersion,
                    motionEnabled = motionEnabled,
                )
                appearance.wallpaper.kind == WallpaperKind.LIVE -> ProceduralLiveWallpaper(id, motionEnabled)
                appearance.wallpaper.kind == WallpaperKind.THREE_D -> ThreeDWallpaper(id, motionEnabled)
                else -> ProceduralStaticWallpaper(id)
            }
            // Readability scrim: keeps text contrast safe even over a very bright or dark image.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(background.copy(alpha = style.spec.scrimAlpha)),
            )
        }
    }
}

@Composable
fun ProceduralStaticWallpaper(sceneId: String, modifier: Modifier = Modifier) {
    val art = remember(sceneId) { WallpaperArt.staticArt(sceneId) }
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(brush = Brush.verticalGradient(listOf(Color(art.top), Color(art.bottom))))
        val w = size.width
        val h = size.height
        drawBlob(Color(art.blobA), Offset(w * 0.22f, h * 0.24f), w * 0.80f)
        drawBlob(Color(art.blobB), Offset(w * 0.82f, h * 0.36f), w * 0.62f)
        drawBlob(Color(art.blobC), Offset(w * 0.48f, h * 0.88f), w * 0.88f)
    }
}

private fun DrawScope.drawBlob(color: Color, center: Offset, radius: Float) {
    if (radius <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = 0.86f),
                color.copy(alpha = 0.40f),
                Color.Transparent,
            ),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

@Composable
fun CustomImageWallpaper(path: String?, version: Long = 0L, modifier: Modifier = Modifier) {
    if (path == null) return
    val context = LocalContext.current
    val file = remember(path) { File(path) }
    val request = remember(file, version) {
        val cacheKey = "${file.absolutePath}:$version"
        ImageRequest.Builder(context)
            .data(file)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .crossfade(false)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.fillMaxSize(),
    )
}

@Composable
fun ProceduralLiveWallpaper(sceneId: String, motionEnabled: Boolean, modifier: Modifier = Modifier) {
    val art = remember(sceneId) { WallpaperArt.liveArt(sceneId) }
    key(sceneId) {
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { context -> LiveWallpaperView(context).apply { setScene(art) } },
            update = { view ->
                view.setScene(art)
                view.setMotionEnabled(motionEnabled)
            },
        )
    }
}

@Composable
fun CustomVideoWallpaper(
    path: String?,
    version: Long = 0L,
    motionEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (path == null) return
    key(path, version) {
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { context -> VideoWallpaperView(context) },
            update = { view ->
                view.setSource(File(path))
                view.setActive(motionEnabled)
            },
        )
    }
}

private class LiveWallpaperView(context: Context) : View(context) {
    private class Blob(
        val color: Long,
        val cx: Float,
        val cy: Float,
        val radius: Float,
        val phase: Float,
        val speed: Float,
        var shader: Shader? = null,
    )

    private var art: LiveArt = WallpaperArt.liveArt(WallpaperCatalog.LIVE_AURORA_ID)
    private var motionEnabled = true
    private var startedAt = SystemClock.uptimeMillis()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val blobPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val speckPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val blobs = ArrayList<Blob>(3)
    private var baseShader: Shader? = null

    init {
        isFocusable = false
        isClickable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun setScene(scene: LiveArt) {
        if (art == scene) return
        art = scene
        rebuild()
        invalidate()
    }

    fun setMotionEnabled(enabled: Boolean) {
        if (motionEnabled == enabled) return
        motionEnabled = enabled
        if (enabled) {
            startedAt = SystemClock.uptimeMillis()
        }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuild()
    }

    private fun rebuild() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        baseShader = LinearGradient(
            0f,
            0f,
            0f,
            h,
            art.top.toInt(),
            art.bottom.toInt(),
            Shader.TileMode.CLAMP,
        )
        blobs.clear()
        val maxDim = max(w, h)
        val layout = listOf(
            floatArrayOf(0.24f, 0.28f, 0.60f, 0.0f, 0.35f),
            floatArrayOf(0.78f, 0.24f, 0.52f, 2.1f, 0.27f),
            floatArrayOf(0.52f, 0.76f, 0.66f, 4.2f, 0.21f),
        )
        art.blobs.take(layout.size).forEachIndexed { index, color ->
            val def = layout[index]
            val cx = w * def[0]
            val cy = h * def[1]
            val radius = maxDim * def[2]
            val intColor = color.toInt()
            val shader = RadialGradient(
                cx,
                cy,
                radius,
                intArrayOf(
                    withAlpha(intColor, 0.70f),
                    withAlpha(intColor, 0.28f),
                    withAlpha(intColor, 0f),
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
            blobs += Blob(color, cx, cy, radius, def[3], def[4]).apply { this.shader = shader }
        }
    }

    override fun onDraw(canvas: AndroidCanvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = if (motionEnabled) (SystemClock.uptimeMillis() - startedAt) / 1000f else 0f
        paint.shader = baseShader
        canvas.drawRect(0f, 0f, w, h, paint)

        for (blob in blobs) {
            val dx = sin(t * blob.speed + blob.phase) * w * 0.085f
            val dy = cos(t * blob.speed * 0.7f + blob.phase * 1.3f) * h * 0.065f
            blobPaint.shader = blob.shader
            canvas.save()
            canvas.translate(dx, dy)
            canvas.drawCircle(blob.cx, blob.cy, blob.radius, blobPaint)
            canvas.restore()
        }

        if (art.specks) {
            val count = 20
            val baseSize = 2.2f * resources.displayMetrics.density
            for (i in 0 until count) {
                val seed = i * 0.6180339f
                val x = ((seed % 1f) + sin(t * 0.45f + i) * 0.025f) * w
                val speed = 0.018f + (i % 5) * 0.005f
                val progress = ((t * speed + i * 0.137f) % 1f)
                val y = h * (1f - progress)
                val fade = 0.25f + 0.25f * (0.5f + 0.5f * sin(t * 1.4f + i))
                speckPaint.color = withAlpha(0xFFFFE0B2.toInt(), fade)
                canvas.drawCircle(x, y, baseSize * (0.7f + (i % 3) * 0.25f), speckPaint)
            }
        }

        if (motionEnabled) {
            // ~30 fps is plenty for slow ambient motion and halves wallpaper draw cost.
            postInvalidateDelayed(33L)
        }
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
        return (color and 0x00FFFFFF) or (a shl 24)
    }
}

private class VideoWallpaperView(context: Context) : VideoView(context) {
    private var active = true
    private var prepared = false
    private var currentPath: String? = null

    init {
        isFocusable = false
        isClickable = false
        keepScreenOn = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setOnPreparedListener { player ->
            player.setVolume(0f, 0f)
            player.isLooping = true
            prepared = true
            if (active) start()
        }
        setOnErrorListener { _, _, _ ->
            prepared = false
            true
        }
    }

    fun setSource(file: File) {
        if (currentPath == file.absolutePath) return
        currentPath = file.absolutePath
        prepared = false
        setVideoURI(Uri.fromFile(file))
    }

    fun setActive(enabled: Boolean) {
        if (active == enabled) return
        active = enabled
        if (prepared) {
            if (active) start() else pause()
        }
    }

    override fun onDetachedFromWindow() {
        runCatching { stopPlayback() }
        super.onDetachedFromWindow()
    }
}
