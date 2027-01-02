package dev.sonara.player.ui.wallpaper

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ThreeDWallpaper(sceneId: String, motionEnabled: Boolean, modifier: Modifier = Modifier) {
    val scene = remember(sceneId) { WallpaperArt.threeDArt(sceneId) }
    key(sceneId) {
        AndroidView(
            modifier = modifier,
            factory = { context ->
                WallpaperGlSurfaceView(context, scene).apply { setMotionEnabled(motionEnabled) }
            },
            update = { view -> view.setMotionEnabled(motionEnabled) },
        )
    }
}

private class WallpaperGlSurfaceView(
    context: Context,
    scene: ThreeDScene,
) : GLSurfaceView(context) {
    private var active = false
    private var resumed = false

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setPreserveEGLContextOnPause(false)
        setRenderer(WallpaperGlRenderer(scene))
        renderMode = RENDERMODE_CONTINUOUSLY
        isFocusable = false
        isClickable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun setMotionEnabled(enabled: Boolean) {
        if (active == enabled) return
        active = enabled
        updateResumeState()
    }

    private fun updateResumeState() {
        if (active && isAttachedToWindow) {
            if (!resumed) {
                onResume()
                resumed = true
            }
        } else if (resumed) {
            onPause()
            resumed = false
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateResumeState()
    }

    override fun onDetachedFromWindow() {
        if (resumed) {
            onPause()
            resumed = false
        }
        super.onDetachedFromWindow()
    }
}

/**
 * Small self-contained GLES 2.0 scene: a background gradient plus floating opaque lit objects
 * (spheres/capsules/octahedra) with a fresnel rim and specular highlight. Opaque rendering keeps
 * depth sorting and blending out of the picture.
 */
private class WallpaperGlRenderer(
    private val scene: ThreeDScene,
) : GLSurfaceView.Renderer {
    private var backgroundProgram = 0
    private var meshProgram = 0
    private var backgroundPosBuffer: FloatBuffer? = null
    private var sphereBuffer: FloatBuffer? = null
    private var sphereVertexCount = 0
    private var octahedronBuffer: FloatBuffer? = null
    private var octahedronVertexCount = 0
    private var backgroundPosLocation = -1
    private var backgroundTopLocation = -1
    private var backgroundBottomLocation = -1
    private var backgroundResolutionLocation = -1
    private var meshPosLocation = -1
    private var meshNormalLocation = -1
    private var meshMvpLocation = -1
    private var meshModelLocation = -1
    private var meshNormalMatLocation = -1
    private var meshColorLocation = -1
    private var meshRimLocation = -1
    private var meshRimPowerLocation = -1

    private val projection = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val viewProjection = FloatArray(16)
    private val model = FloatArray(16)
    private val inverseModel = FloatArray(16)
    private val normalMatrix = FloatArray(16)
    private val normal3 = FloatArray(9)
    private val mvp = FloatArray(16)
    private var viewportWidth = 1
    private var viewportHeight = 1
    private val startedAt = SystemClock.uptimeMillis()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glClearColor(red(scene.bottom), green(scene.bottom), blue(scene.bottom), 1f)
        backgroundProgram = compileProgram(BACKGROUND_VERTEX, BACKGROUND_FRAGMENT)
        meshProgram = compileProgram(MESH_VERTEX, MESH_FRAGMENT)

        if (backgroundProgram != 0) {
            backgroundPosLocation = GLES20.glGetAttribLocation(backgroundProgram, "aPos")
            backgroundTopLocation = GLES20.glGetUniformLocation(backgroundProgram, "uTop")
            backgroundBottomLocation = GLES20.glGetUniformLocation(backgroundProgram, "uBottom")
            backgroundResolutionLocation = GLES20.glGetUniformLocation(backgroundProgram, "uResolution")
        }
        if (meshProgram != 0) {
            meshPosLocation = GLES20.glGetAttribLocation(meshProgram, "aPos")
            meshNormalLocation = GLES20.glGetAttribLocation(meshProgram, "aNormal")
            meshMvpLocation = GLES20.glGetUniformLocation(meshProgram, "uMvp")
            meshModelLocation = GLES20.glGetUniformLocation(meshProgram, "uModel")
            meshNormalMatLocation = GLES20.glGetUniformLocation(meshProgram, "uNormalMat")
            meshColorLocation = GLES20.glGetUniformLocation(meshProgram, "uColor")
            meshRimLocation = GLES20.glGetUniformLocation(meshProgram, "uRim")
            meshRimPowerLocation = GLES20.glGetUniformLocation(meshProgram, "uRimPower")
        }

        backgroundPosBuffer = floatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
        val sphere = sphereGeometry()
        sphereVertexCount = sphere.size / 6
        sphereBuffer = floatBuffer(sphere)
        val octahedron = octahedronGeometry()
        octahedronVertexCount = octahedron.size / 6
        octahedronBuffer = floatBuffer(octahedron)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
        Matrix.perspectiveM(
            projection,
            0,
            45f,
            viewportWidth.toFloat() / viewportHeight.toFloat(),
            0.1f,
            20f,
        )
        Matrix.setIdentityM(viewMatrix, 0)
        Matrix.translateM(viewMatrix, 0, 0f, 0f, -3.4f)
        Matrix.multiplyMM(viewProjection, 0, projection, 0, viewMatrix, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)

        drawBackground()
        drawObjects()
    }

    private fun drawBackground() {
        if (backgroundProgram == 0) {
            GLES20.glClearColor(red(scene.bottom), green(scene.bottom), blue(scene.bottom), 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            return
        }
        GLES20.glUseProgram(backgroundProgram)
        GLES20.glUniform3f(backgroundTopLocation, red(scene.top), green(scene.top), blue(scene.top))
        GLES20.glUniform3f(backgroundBottomLocation, red(scene.bottom), green(scene.bottom), blue(scene.bottom))
        GLES20.glUniform2f(backgroundResolutionLocation, viewportWidth.toFloat(), viewportHeight.toFloat())
        val buffer = backgroundPosBuffer ?: return
        GLES20.glEnableVertexAttribArray(backgroundPosLocation)
        GLES20.glVertexAttribPointer(backgroundPosLocation, 2, GLES20.GL_FLOAT, false, 0, buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(backgroundPosLocation)
    }

    private fun drawObjects() {
        if (meshProgram == 0) return
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(meshProgram)

        val elapsed = (SystemClock.uptimeMillis() - startedAt) / 1000f
        for (item in scene.objects) {
            drawObject(item, elapsed)
        }
    }

    private fun drawObject(item: ThreeDObject, elapsed: Float) {
        val useOctahedron = item.shape == ThreeDShape.OCTAHEDRON
        val buffer = (if (useOctahedron) octahedronBuffer else sphereBuffer) ?: return
        val count = if (useOctahedron) octahedronVertexCount else sphereVertexCount

        val floatY = sin(elapsed * item.floatSpeed + item.phase) * item.floatAmp
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, item.x, item.y + floatY, item.z)
        Matrix.rotateM(model, 0, item.phase * 40f + elapsed * item.spin, 0.35f, 1f, 0.2f)
        Matrix.rotateM(model, 0, item.tilt, 1f, 0f, 0.4f)
        Matrix.scaleM(model, 0, item.scaleX, item.scaleY, item.scaleZ)
        Matrix.multiplyMM(mvp, 0, viewProjection, 0, model, 0)

        Matrix.invertM(inverseModel, 0, model, 0)
        Matrix.transposeM(normalMatrix, 0, inverseModel, 0)
        // Column-major top-left 3x3 of the inverse-transpose model matrix.
        normal3[0] = normalMatrix[0]; normal3[1] = normalMatrix[1]; normal3[2] = normalMatrix[2]
        normal3[3] = normalMatrix[4]; normal3[4] = normalMatrix[5]; normal3[5] = normalMatrix[6]
        normal3[6] = normalMatrix[8]; normal3[7] = normalMatrix[9]; normal3[8] = normalMatrix[10]

        GLES20.glUniformMatrix4fv(meshMvpLocation, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(meshModelLocation, 1, false, model, 0)
        GLES20.glUniformMatrix3fv(meshNormalMatLocation, 1, false, normal3, 0)
        GLES20.glUniform3f(meshColorLocation, red(item.color), green(item.color), blue(item.color))
        GLES20.glUniform3f(meshRimLocation, red(item.rim), green(item.rim), blue(item.rim))
        GLES20.glUniform1f(meshRimPowerLocation, item.rimPower)

        val stride = 6 * Float.SIZE_BYTES
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(meshPosLocation)
        GLES20.glVertexAttribPointer(meshPosLocation, 3, GLES20.GL_FLOAT, false, stride, buffer)
        buffer.position(3)
        GLES20.glEnableVertexAttribArray(meshNormalLocation)
        GLES20.glVertexAttribPointer(meshNormalLocation, 3, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
        GLES20.glDisableVertexAttribArray(meshPosLocation)
        GLES20.glDisableVertexAttribArray(meshNormalLocation)
    }

    private fun floatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }

    /** Unit sphere; per-object scale sets the radius. */
    private fun sphereGeometry(rings: Int = 20, sectors: Int = 30): FloatArray {
        val values = ArrayList<Float>((rings * sectors * 6) * 6)
        fun point(ring: Int, sector: Int): FloatArray {
            val theta = PI * ring / rings
            val phi = 2.0 * PI * sector / sectors
            val x = (sin(theta) * cos(phi)).toFloat()
            val y = cos(theta).toFloat()
            val z = (sin(theta) * sin(phi)).toFloat()
            return floatArrayOf(x, y, z)
        }
        fun add(unit: FloatArray) {
            values += unit[0]; values += unit[1]; values += unit[2]
            values += unit[0]; values += unit[1]; values += unit[2]
        }
        for (ring in 0 until rings) {
            for (sector in 0 until sectors) {
                val p00 = point(ring, sector)
                val p01 = point(ring, sector + 1)
                val p10 = point(ring + 1, sector)
                val p11 = point(ring + 1, sector + 1)
                add(p00); add(p10); add(p01)
                add(p01); add(p10); add(p11)
            }
        }
        return values.toFloatArray()
    }

    private fun octahedronGeometry(): FloatArray {
        val top = floatArrayOf(0f, 1f, 0f)
        val bottom = floatArrayOf(0f, -1f, 0f)
        val ring = listOf(
            floatArrayOf(0.72f, 0f, 0f),
            floatArrayOf(0f, 0f, 0.72f),
            floatArrayOf(-0.72f, 0f, 0f),
            floatArrayOf(0f, 0f, -0.72f),
        )
        val values = ArrayList<Float>(8 * 3 * 6)
        fun addFace(a: FloatArray, b: FloatArray, c: FloatArray) {
            val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
            val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val length = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
            nx /= length; ny /= length; nz /= length
            for (p in listOf(a, b, c)) {
                values += p[0]; values += p[1]; values += p[2]
                values += nx; values += ny; values += nz
            }
        }
        for (index in ring.indices) {
            val first = ring[index]
            val second = ring[(index + 1) % ring.size]
            addFace(top, first, second)
            addFace(bottom, second, first)
        }
        return values.toFloatArray()
    }

    private fun compileProgram(vertexSource: String, fragmentSource: String): Int {
        val vertex = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragment = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        if (vertex == 0 || fragment == 0) {
            if (vertex != 0) GLES20.glDeleteShader(vertex)
            if (fragment != 0) GLES20.glDeleteShader(fragment)
            return 0
        }
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vertex)
        GLES20.glAttachShader(program, fragment)
        GLES20.glLinkProgram(program)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)
        if (status[0] == 0) {
            Log.w(TAG, "Wallpaper GL program link failed: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            return 0
        }
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.w(TAG, "Wallpaper GL shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun red(argb: Long): Float = ((argb shr 16) and 0xFF) / 255f
    private fun green(argb: Long): Float = ((argb shr 8) and 0xFF) / 255f
    private fun blue(argb: Long): Float = (argb and 0xFF) / 255f

    private companion object {
        const val TAG = "WallpaperGl"

        const val BACKGROUND_VERTEX = """
            attribute vec2 aPos;
            void main() {
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
        """

        const val BACKGROUND_FRAGMENT = """
            precision mediump float;
            uniform vec3 uTop;
            uniform vec3 uBottom;
            uniform vec2 uResolution;
            void main() {
                float t = clamp(gl_FragCoord.y / max(uResolution.y, 1.0), 0.0, 1.0);
                gl_FragColor = vec4(mix(uBottom, uTop, t), 1.0);
            }
        """

        const val MESH_VERTEX = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform mat3 uNormalMat;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            varying vec3 vWorld;
            void main() {
                vec4 world = uModel * vec4(aPos, 1.0);
                vWorld = world.xyz;
                vNormal = uNormalMat * aNormal;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        const val MESH_FRAGMENT = """
            precision mediump float;
            uniform vec3 uColor;
            uniform vec3 uRim;
            uniform float uRimPower;
            varying vec3 vNormal;
            varying vec3 vWorld;
            void main() {
                vec3 n = normalize(vNormal);
                vec3 viewDir = normalize(-vWorld);
                vec3 lightDir = normalize(vec3(0.45, 0.8, 0.6));
                float light = max(dot(n, lightDir), 0.0);
                float rim = pow(1.0 - max(dot(n, viewDir), 0.0), uRimPower);
                vec3 halfDir = normalize(lightDir + viewDir);
                float spec = pow(max(dot(n, halfDir), 0.0), 42.0);
                vec3 base = mix(uColor * 0.30, uColor, light);
                vec3 color = mix(base, uRim, rim * 0.9) + vec3(0.55) * spec;
                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}
