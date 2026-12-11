package app.kalil.ui.more

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalil.data.TestDb
import app.kalil.ui.eventually
import app.kalil.ui.theme.KalilTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 011 T612 (FR-H10, ux §8): More — Claude only once set up (with its unread mark), Medication only while on. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class T612MoreTest {
    @get:Rule val compose = createComposeRule()

    private val t by lazy { TestDb() }
    private var made = false

    @After fun close() {
        if (made) t.close()
    }

    @Test
    fun `ux 8 order - without Claude and the module, Claude and Medication stay out`() {
        assertThat(moreItems(MoreUi())).containsExactly(
            MoreItem.WATER,
            MoreItem.WEIGHT,
            MoreItem.MOVEMENT,
            MoreItem.FASTING,
            MoreItem.CHANGES,
            MoreItem.DELETED,
            MoreItem.MY_FOODS,
            MoreItem.SETTINGS,
            MoreItem.ABOUT,
        ).inOrder()
    }

    @Test
    fun `ux 8 order - Claude first once set up, Medication after Movement while on (P13)`() {
        val items = moreItems(MoreUi(claude = true, med = true))
        assertThat(items.first()).isEqualTo(MoreItem.CLAUDE)
        assertThat(items.indexOf(MoreItem.MED)).isEqualTo(items.indexOf(MoreItem.MOVEMENT) + 1)
        assertThat(items).hasSize(11)
    }

    @Test
    fun `every row is one 48 dp tap that opens its place, and Claude says it has news`() {
        var opened: MoreItem? = null
        compose.setContent { KalilTheme { MoreScreen(MoreUi(claude = true, claudeUnread = true)) { opened = it } } }
        compose.onNodeWithText("More").assertExists() // the screen's title
        moreItems(MoreUi(claude = true)).forEach { item ->
            compose.onNodeWithTag(moreTag(item)).performScrollTo().assertHasClickAction().assertHeightIsAtLeast(48.dp)
        }
        compose.onNode(hasContentDescription("Claude, new message")).assertExists()
        compose.onNodeWithTag(moreTag(MoreItem.WATER)).performScrollTo().performClick()
        assertThat(opened).isEqualTo(MoreItem.WATER)
    }

    @Test
    @Config(qualifiers = "iw-w411dp-h891dp-xxhdpi", fontScale = 2f)
    fun `Hebrew RTL at 200 percent - every row reachable, in plain Hebrew`() {
        compose.setContent { KalilTheme { MoreScreen(MoreUi(med = true)) {} } }
        compose.onNodeWithText("עוד").assertExists()
        // 013 A-6 (T648): the About row is „על קליל“.
        listOf("שתייה", "משקל", "תנועה", "טיפול תרופתי", "צום", "שינויים", "נמחקו לאחרונה", "הגדרות", "על קליל")
            .forEach { compose.onNode(hasContentDescription(it)).performScrollTo().assertExists() } // one node each
        moreItems(MoreUi(med = true)).forEach { compose.onNode(hasTestTag(moreTag(it))).performScrollTo() }
    }

    @Test
    fun `the unread mark follows Claude's messages, the module follows its switch`() {
        made = true
        val vm = MoreViewModel(t.db.claudeMessageDao(), t.db, t.dayClock)
        assertThat(runBlocking { vm.observe().first() }.claudeUnread).isFalse()
        val now = t.dayClock.nowMillis()
        runBlocking {
            t.db.claudeMessageDao().upsert(
                app.kalil.data.entity.ClaudeMessageEntity(
                    "m1",
                    now,
                    now,
                    null,
                    "r1",
                    app.kalil.core.model.MessageType.INSIGHT,
                    title = "Protein is on track",
                    bodyMd = "Keep it up.",
                    deliverAt = now - 60_000,
                    dedupeKey = "insight:1",
                ),
            )
            t.db.medSettingsDao().upsert(
                app.kalil.data.entity.MedSettingsEntity(createdAt = now, updatedAt = now, enabled = true),
            )
        }
        compose.eventually { runBlocking { vm.observe().first() }.let { it.claudeUnread && it.med } }
    }
}
