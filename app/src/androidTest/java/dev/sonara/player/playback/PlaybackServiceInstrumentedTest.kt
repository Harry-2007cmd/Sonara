package dev.sonara.player.playback

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@UnstableApi
@RunWith(AndroidJUnit4::class)
class PlaybackServiceInstrumentedTest {

    @Test
    fun sessionToken_connectsToService_andExposesControllerState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val token = PlaybackService.sessionToken(context)

        val future = MediaController.Builder(context, token).buildAsync()
        val latch = CountDownLatch(1)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        future.addListener(
            { latch.countDown() },
            mainExecutor,
        )

        val connected = latch.await(5, TimeUnit.SECONDS)
        val controller = try {
            if (connected && future.isDone && !future.isCancelled) future.get() else null
        } catch (_: Exception) {
            null
        } finally {
            // Always release; safe even if the future did not complete successfully.
            MediaController.releaseFuture(future)
        }

        assertTrue("Timed out waiting for MediaController to connect", connected)
        assertNotNull("Expected a MediaController instance", controller)
        controller?.let {
            assertTrue("Expected mediaItemCount >= 0", it.mediaItemCount >= 0)
            it.release()
        }
    }
}
