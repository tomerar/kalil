package app.kalil.ui

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput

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

/**
 * B41 for view-model tests with no Compose content: idles the Robolectric main looper (where `viewModelScope` runs)
 * between checks, until [check] holds; a check that throws counts as false. Fails after [timeoutMs] naming [what].
 */
fun eventuallyIdle(what: () -> Any? = { null }, timeoutMs: Long = 10_000, check: () -> Boolean) {
    val end = System.currentTimeMillis() + timeoutMs
    while (true) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        if (runCatching(check).getOrDefault(false)) return
        check(System.currentTimeMillis() < end) {
            "condition still false after $timeoutMs ms" + (what()?.let { ": $it" } ?: "")
        }
        Thread.sleep(POLL_MS)
    }
}

/**
 * 011 T611: an app test that logs through the "+" FAB („Log something“) on Food opens the Food tab first (the +1 tap
 * SC-H4 allows for the tab). 014 T664 (D-109): the FAB is the frame's on all four tabs; on Food it logs for Food's day.
 */
fun ComposeTestRule.toFoodTab() {
    val tab = androidx.compose.ui.test.hasText("Food") and androidx.compose.ui.test.isSelectable()
    waitUntilAtLeastOneExists(tab, 10_000)
    onNode(tab).performClick()
    waitUntilAtLeastOneExists(androidx.compose.ui.test.hasContentDescription("Log something"), 10_000)
}

/**
 * B41 (lost taps in full runs): a screen whose data arrives in several emissions (Room and DataStore reads off the
 * main thread — a banner, a hint, the med card's lines) can move a node the test has just scrolled to off the
 * screen. `performClick()` then injects the touch at a point outside the window: the tap is lost and the test waits
 * 10–30 s for an effect that never comes. This clicks only while some of the node is on screen — the check and the
 * click see the same layout — and otherwise scrolls it back into view and tries again. Still exactly one click.
 */
fun SemanticsNodeInteraction.clickOnScreen(timeoutMs: Long = 10_000) {
    val end = System.currentTimeMillis() + timeoutMs
    while (true) {
        var clicked = false
        performTouchInput {
            if (visibleSize.width > 0 && visibleSize.height > 0) {
                click()
                clicked = true
            }
        }
        if (clicked) return
        check(System.currentTimeMillis() < end) { "the node was never on screen to click in $timeoutMs ms" }
        runCatching { performScrollTo() }
    }
}

/**
 * T687 (BUG-154, the lost-tap flakes T647 A-32 / F75_E3 and kin): Today's cards arrive in several emissions from Room
 * and DataStore on other threads, which `waitForIdle` does not wait for — a banner or line landing above the target
 * between the click's down and up moves it past the touch slop, Compose cancels the click, and the test waits 10 s for
 * an effect that never comes. This clicks once the node has kept the same bounds for [STILL_POLLS] polls in a row
 * (the screen has stopped moving), then clicks as [clickOnScreen] does. Still exactly one click.
 */
fun SemanticsNodeInteraction.clickWhenStill(timeoutMs: Long = 10_000) {
    val end = System.currentTimeMillis() + timeoutMs
    var last: androidx.compose.ui.geometry.Rect? = null
    var still = 0
    val seen = ArrayDeque<androidx.compose.ui.geometry.Rect?>()
    while (still < STILL_POLLS) {
        val now = runCatching { fetchSemanticsNode().boundsInRoot }.getOrNull()
        still = if (now != null && now == last) still + 1 else 0
        last = now
        seen.addLast(now)
        if (seen.size > STILL_POLLS * 2) seen.removeFirst()
        check(System.currentTimeMillis() < end) { "the node never stopped moving in $timeoutMs ms: $seen" }
        Thread.sleep(STILL_POLL_MS)
    }
    clickOnScreen(timeoutMs)
}

private const val STILL_POLLS = 3
private const val STILL_POLL_MS = 50L

/**
 * BUG-154 (F04_G1 under load): a list that is still filling in can push the row it was just scrolled to out of
 * composition. Scrolls the list to [target] and clicks it once it is still; a try that finds no still, on-screen row
 * has not clicked, so it scrolls again. Still exactly one click.
 */
fun ComposeTestRule.scrollAndClickWhenStill(
    target: androidx.compose.ui.test.SemanticsMatcher,
    timeoutMs: Long = 10_000,
) {
    val end = System.currentTimeMillis() + timeoutMs
    var last: Throwable? = null
    while (System.currentTimeMillis() < end) {
        val done = runCatching {
            onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                .performScrollToNode(target)
            onAllNodes(target)[0].clickWhenStill(TRY_MS)
        }
        if (done.isSuccess) return
        last = done.exceptionOrNull()
    }
    throw IllegalStateException("no still row to click in $timeoutMs ms", last)
}

private const val TRY_MS = 2_000L
