package dev.sonara.player.ui.wallpaper

import dev.sonara.player.appearance.WallpaperCatalog

data class StaticArt(
    val top: Long,
    val bottom: Long,
    val blobA: Long,
    val blobB: Long,
    val blobC: Long,
)

data class LiveArt(
    val top: Long,
    val bottom: Long,
    val blobs: List<Long>,
    val specks: Boolean,
)

enum class ThreeDShape { SPHERE, OCTAHEDRON, CAPSULE }

/** One floating 3D object. Positions/scales are in world units; camera sits at z = -3.4. */
data class ThreeDObject(
    val shape: ThreeDShape,
    val x: Float,
    val y: Float,
    val z: Float,
    val scaleX: Float,
    val scaleY: Float,
    val scaleZ: Float,
    val color: Long,
    val rim: Long,
    val rimPower: Float = 2.4f,
    val spin: Float = 20f,
    val tilt: Float = 20f,
    val floatAmp: Float = 0.06f,
    val floatSpeed: Float = 0.6f,
    val phase: Float = 0f,
)

data class ThreeDScene(
    val top: Long,
    val bottom: Long,
    val objects: List<ThreeDObject>,
)

/** Original procedural art definitions; no third-party wallpaper assets are bundled. */
object WallpaperArt {
    private val terracotta = StaticArt(
        top = 0xFFF3D4B8,
        bottom = 0xFFC77A4E,
        blobA = 0xFFE8A06A,
        blobB = 0xFF9C4A2A,
        blobC = 0xFFF7E2C4,
    )

    private val frost = StaticArt(
        top = 0xFFB8D4F0,
        bottom = 0xFF394E78,
        blobA = 0xFF9BC6FF,
        blobB = 0xFF6B5CA8,
        blobC = 0xFFE6F2FF,
    )

    private val midnight = StaticArt(
        top = 0xFF0D1330,
        bottom = 0xFF252052,
        blobA = 0xFF5C4FD0,
        blobB = 0xFF1B6FA8,
        blobC = 0xFFB18CFF,
    )

    private val auroraStatic = StaticArt(
        top = 0xFF05201C,
        bottom = 0xFF143A4E,
        blobA = 0xFF2DD4BF,
        blobB = 0xFF8B5CF6,
        blobC = 0xFF34D399,
    )

    fun staticArt(id: String): StaticArt = when (id) {
        WallpaperCatalog.STATIC_FROST_ID -> frost
        WallpaperCatalog.STATIC_MIDNIGHT_ID -> midnight
        WallpaperCatalog.STATIC_AURORA_ID -> auroraStatic
        else -> terracotta
    }

    fun liveArt(id: String): LiveArt = when (id) {
        WallpaperCatalog.LIVE_EMBERS_ID -> LiveArt(
            top = 0xFF1B0D08,
            bottom = 0xFF3A160C,
            blobs = listOf(0xFFFF8A4C, 0xFFFFC46B, 0xFFE2522E),
            specks = true,
        )
        else -> LiveArt(
            top = 0xFF06131A,
            bottom = 0xFF10243A,
            blobs = listOf(0xFF2DD4BF, 0xFF38BDF8, 0xFF8B5CF6),
            specks = false,
        )
    }

    fun threeDArt(id: String): ThreeDScene = when (id) {
        WallpaperCatalog.THREE_D_PRISM_ID -> ThreeDScene(
            top = 0xFF1A0F24,
            bottom = 0xFF3A1A44,
            objects = listOf(
                crystal(0f, 0f, 0f, 0.82f, color = 0xFFFFB86B, rim = 0xFFFF6B9E, spin = 28f),
            ),
        )
        WallpaperCatalog.THREE_D_BUBBLES_ID -> ThreeDScene(
            top = 0xFF07202E,
            bottom = 0xFF0E3B4E,
            objects = listOf(
                bubble(-0.46f, 0.78f, 0.15f, 0.44f, 0xFF8BE9FD, 0xFFE0FBFF, 0f, 0.40f),
                bubble(0.42f, 0.52f, -0.10f, 0.34f, 0xFFA5B4FC, 0xFFFFD1FA, 1.3f, 0.55f),
                bubble(-0.10f, 0.10f, 0.25f, 0.56f, 0xFF6EE7B7, 0xFFCFFAFE, 2.6f, 0.34f),
                bubble(0.50f, -0.22f, 0.05f, 0.28f, 0xFFF9A8D4, 0xFFFFE4E6, 3.9f, 0.62f),
                bubble(-0.50f, -0.48f, 0.20f, 0.38f, 0xFF93C5FD, 0xFFE0F2FE, 5.1f, 0.48f),
                bubble(0.16f, -0.78f, -0.05f, 0.32f, 0xFFC4B5FD, 0xFFF5D0FE, 0.7f, 0.52f),
                bubble(-0.24f, 1.08f, -0.20f, 0.22f, 0xFFFDE68A, 0xFFFFF7D6, 2.0f, 0.44f),
                bubble(0.30f, 0.98f, 0.22f, 0.18f, 0xFF99F6E4, 0xFFCCFBF1, 4.4f, 0.58f),
                bubble(0.02f, -0.34f, -0.24f, 0.24f, 0xFFBAE6FD, 0xFFFFFFFF, 5.8f, 0.50f),
            ),
        )
        WallpaperCatalog.THREE_D_IRIDESCENT_ID -> ThreeDScene(
            top = 0xFF120C26,
            bottom = 0xFF2A1550,
            objects = listOf(
                orb(-0.28f, 0.72f, 0.10f, 0.62f, 0xFF9BF6FF, 0xFFFF8AD8, spin = 16f, rimPower = 2.0f),
                orb(0.42f, -0.05f, -0.10f, 0.72f, 0xFFB8A1FF, 0xFF5EF2C8, spin = 12f, rimPower = 1.9f),
                orb(-0.30f, -0.78f, 0.15f, 0.56f, 0xFFFFC6A5, 0xFFB48CFF, spin = 18f, rimPower = 2.1f),
            ),
        )
        WallpaperCatalog.THREE_D_CAPSULES_ID -> ThreeDScene(
            top = 0xFF10122A,
            bottom = 0xFF251A44,
            objects = listOf(
                capsule(-0.38f, 0.80f, 0.05f, 0.26f, 0.46f, 0xFF6EE7F9, 0xFFF472D0, spin = 34f, tilt = 34f, phase = 0.4f),
                capsule(0.40f, 0.30f, -0.10f, 0.24f, 0.40f, 0xFFC4B5FD, 0xFFFFE4A3, spin = -28f, tilt = 48f, phase = 1.8f),
                capsule(-0.26f, -0.42f, 0.20f, 0.28f, 0.50f, 0xFF86EFAC, 0xFF7DD3FC, spin = 24f, tilt = 26f, phase = 3.1f),
                capsule(0.36f, -0.84f, 0.00f, 0.22f, 0.38f, 0xFFFFA5C8, 0xFFFFF1B8, spin = -38f, tilt = 42f, phase = 4.6f),
            ),
        )
        WallpaperCatalog.THREE_D_NEON_ID -> ThreeDScene(
            top = 0xFF05010F,
            bottom = 0xFF15042B,
            objects = listOf(
                orb(0.00f, 0.72f, 0.10f, 0.52f, 0xFFB026FF, 0xFFFF2BD6, spin = 14f, rimPower = 1.7f),
                orb(-0.50f, 0.12f, -0.05f, 0.40f, 0xFF00E5FF, 0xFF7DF9FF, spin = 20f, rimPower = 1.6f),
                orb(0.52f, 0.02f, 0.05f, 0.44f, 0xFFFF2E88, 0xFFFF8AC7, spin = 18f, rimPower = 1.7f),
                orb(-0.18f, -0.62f, 0.15f, 0.36f, 0xFF6D5BFF, 0xFFB9B4FF, spin = 24f, rimPower = 1.8f),
                orb(0.30f, -0.94f, -0.12f, 0.28f, 0xFF00FFA3, 0xFF9BFFD8, spin = 26f, rimPower = 1.8f),
            ),
        )
        WallpaperCatalog.THREE_D_CRYSTALS_ID -> ThreeDScene(
            top = 0xFF0E1220,
            bottom = 0xFF262041,
            objects = listOf(
                crystal(-0.40f, 0.78f, 0.08f, 0.42f, color = 0xFFFFD08A, rim = 0xFFFF9AB8, spin = 32f),
                crystal(0.44f, 0.44f, -0.10f, 0.34f, color = 0xFFB5D8FF, rim = 0xFFD6C8FF, spin = -26f, phase = 1.1f),
                crystal(-0.12f, 0.05f, 0.20f, 0.50f, color = 0xFFC6F6E4, rim = 0xFF9CE7FF, spin = 24f, phase = 2.2f),
                crystal(0.48f, -0.42f, 0.02f, 0.32f, color = 0xFFFFB6D9, rim = 0xFFC4B5FD, spin = -34f, phase = 3.3f),
                crystal(-0.46f, -0.70f, -0.08f, 0.36f, color = 0xFFFFE29A, rim = 0xFFFFB38A, spin = 30f, phase = 4.4f),
                crystal(0.12f, -1.04f, 0.14f, 0.28f, color = 0xFFB9C6FF, rim = 0xFF8BE9FD, spin = 38f, phase = 5.5f),
            ),
        )
        else -> ThreeDScene(
            top = 0xFF0A1424,
            bottom = 0xFF1A2F52,
            objects = listOf(
                orb(0f, 0f, 0f, 0.82f, color = 0xFF7CD7FF, rim = 0xFFA78BFA, spin = 22f),
            ),
        )
    }

    private fun orb(
        x: Float,
        y: Float,
        z: Float,
        radius: Float,
        color: Long,
        rim: Long,
        spin: Float = 20f,
        rimPower: Float = 2.4f,
        phase: Float = 0f,
    ) = ThreeDObject(
        shape = ThreeDShape.SPHERE,
        x = x, y = y, z = z,
        scaleX = radius, scaleY = radius, scaleZ = radius,
        color = color, rim = rim,
        rimPower = rimPower, spin = spin, tilt = 18f,
        floatAmp = 0.05f, floatSpeed = 0.55f, phase = phase,
    )

    private fun bubble(
        x: Float,
        y: Float,
        z: Float,
        radius: Float,
        color: Long,
        rim: Long,
        phase: Float,
        floatSpeed: Float,
    ) = ThreeDObject(
        shape = ThreeDShape.SPHERE,
        x = x, y = y, z = z,
        scaleX = radius, scaleY = radius, scaleZ = radius,
        color = color, rim = rim,
        rimPower = 2.0f, spin = 9f, tilt = 12f,
        floatAmp = 0.09f, floatSpeed = floatSpeed, phase = phase,
    )

    private fun capsule(
        x: Float,
        y: Float,
        z: Float,
        radius: Float,
        halfHeight: Float,
        color: Long,
        rim: Long,
        spin: Float,
        tilt: Float,
        phase: Float,
    ) = ThreeDObject(
        shape = ThreeDShape.CAPSULE,
        x = x, y = y, z = z,
        scaleX = radius, scaleY = halfHeight, scaleZ = radius,
        color = color, rim = rim,
        rimPower = 2.0f, spin = spin, tilt = tilt,
        floatAmp = 0.07f, floatSpeed = 0.5f, phase = phase,
    )

    private fun crystal(
        x: Float,
        y: Float,
        z: Float,
        scale: Float,
        color: Long,
        rim: Long,
        spin: Float,
        tilt: Float = 24f,
        phase: Float = 0f,
    ) = ThreeDObject(
        shape = ThreeDShape.OCTAHEDRON,
        x = x, y = y, z = z,
        scaleX = scale, scaleY = scale, scaleZ = scale,
        color = color, rim = rim,
        rimPower = 2.4f, spin = spin, tilt = tilt,
        floatAmp = 0.08f, floatSpeed = 0.5f, phase = phase,
    )
}
