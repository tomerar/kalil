package app.kalil.ui

import androidx.compose.ui.test.junit4.ComposeTestRule

/**
 * T453 (flaky F12_G1 root cause): `waitUntil { runBlocking { db… } }` blocks the Robolectric main looper during
 * each check, and a view model's save resumes on that looper — whether it ever runs depends on timing, so such
 * tests flaked under full-suite load. This idles the main looper (waitForIdle) between checks, so the save always
 * gets to run.
 */
fun ComposeTestRule.eventually(timeoutMs: Long = 10_000, check: () -> Boolean) {
    val end = System.currentTimeMillis() + timeoutMs
    while (true) {
        waitForIdle()
        if (check()) return
        check(System.currentTimeMillis() < end) { "condition still false after $timeoutMs ms" }
        Thread.sleep(POLL_MS)
    }
}

private const val POLL_MS = 20L
