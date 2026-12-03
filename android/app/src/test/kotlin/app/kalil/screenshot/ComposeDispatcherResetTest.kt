package app.kalil.screenshot

import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext

/**
 * T575 Part B: the state a full run left behind (an earlier test's dispatch message dropped by the looper reset)
 * is rebuilt here, and [restartComposeMainDispatcher] makes the dispatcher run its queue again.
 */
@RunWith(AndroidJUnit4::class)
class ComposeDispatcherResetTest {
    @Test
    fun `a lost dispatch - the queued work never runs until the dispatcher is restarted`() {
        val main = AndroidUiDispatcher.Main[ContinuationInterceptor] as AndroidUiDispatcher
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        listOf("scheduledTrampolineDispatch", "scheduledFrameDispatch").forEach {
            main.javaClass.getDeclaredField(it).apply { isAccessible = true }.setBoolean(main, true)
        }
        var ran = false
        main.dispatch(EmptyCoroutineContext, Runnable { ran = true })
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertThat(ran).isFalse() // stuck: nothing posted, as in the full run

        restartComposeMainDispatcher()
        assertThat(ran).isTrue()
    }
}
