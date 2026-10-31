@file:OptIn(ExperimentalTime::class)

package com.dong.remna.videoshots

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.data.onboarding.AndroidSampleScreenshots
import com.dong.remna.core.designsystem.components.RemnaToastHost
import com.dong.remna.core.designsystem.components.RemnaToastMessage
import com.dong.remna.core.designsystem.components.RemnaToastTone
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.KindChoices
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.WritableCalendar
import com.dong.remna.core.domain.contact.ContactCard
import com.dong.remna.core.domain.contact.ContactDraft
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.place.PlaceDraft
import com.dong.remna.core.domain.task.TaskCard
import com.dong.remna.core.domain.task.TaskDraft
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.ui.KindSticker
import com.dong.remna.core.ui.KindStickerArt
import com.dong.remna.core.ui.rememberKindStickerArt
import com.dong.remna.feature.draft.ui.calendar.CalendarDraftUiState
import com.dong.remna.feature.draft.ui.calendar.CalendarPermissionState
import com.dong.remna.feature.draft.ui.calendar.DraftScreen
import com.dong.remna.feature.draft.ui.contact.ReviewContactScreen
import com.dong.remna.feature.draft.ui.contact.ReviewContactUiState
import com.dong.remna.feature.draft.ui.note.ReviewNoteScreen
import com.dong.remna.feature.draft.ui.note.ReviewNoteUiState
import com.dong.remna.feature.draft.ui.place.ReviewPlaceScreen
import com.dong.remna.feature.draft.ui.place.ReviewPlaceUiState
import com.dong.remna.feature.draft.ui.switchkind.KindSwitcherContent
import com.dong.remna.feature.draft.ui.switchkind.KindSwitcherUiState
import com.dong.remna.feature.draft.ui.task.ReviewTaskScreen
import com.dong.remna.feature.draft.ui.task.ReviewTaskUiState
import com.dong.remna.feature.draft.ui.vocabulary.ReviewWordScreen
import com.dong.remna.feature.draft.ui.vocabulary.ReviewWordUiState
import com.dong.remna.feature.intake.ui.preview.PreviewScreen
import com.dong.remna.feature.intake.ui.preview.PreviewUiState
import com.dong.remna.feature.library.ui.detail.CalendarItemDetailScreen
import com.dong.remna.feature.library.ui.detail.SavedItemDetailUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.time.ExperimentalTime

/**
 * Draws the real screens of the app with made-up data and saves each one as a PNG, for the short
 * marketing video in `marketing/short-video`. Nothing calls the backend or the AI.
 *
 * The sample clock is fixed to 13 October 2026, so the event poster always says Saturday,
 * October 24, 2026, the same date as the event draft.
 */
@RunWith(AndroidJUnit4::class)
class VideoShotsCapture {

    @get:Rule
    val compose = createComposeRule()

    private val arguments = InstrumentationRegistry.getArguments()
    private val widthDp = arguments.getString("shotWidth")?.toIntOrNull() ?: 412
    private val heightDp = arguments.getString("shotHeight")?.toIntOrNull() ?: 915
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val zone = TimeZone.currentSystemDefault()
    private val now = LocalDateTime(2026, 10, 13, 9, 30)
    private val sampleClock = Clock.fixed(Instant.parse("2026-10-13T13:30:00Z"), ZoneId.systemDefault())

    private val eventDraft = CalendarDraft(
        title = "Northside Design Meetup",
        startDate = "2026-10-24",
        startTime = "18:30",
        endDate = "2026-10-24",
        endTime = "21:00",
        timeZone = zone.id,
        location = "The Foundry, 44 Bridge St",
        notes = "Talks · Drinks · Portfolio night",
        reminderMinutesBeforeStart = 30,
    )

    private val calendars = listOf(
        WritableCalendar(id = "1", title = "Personal", accountName = "alex@example.com", isPrimary = true),
        WritableCalendar(id = "2", title = "Work", accountName = "alex@example.com", isPrimary = false),
    )

    private val savedEvent = SavedItem.Event(
        id = "event-1",
        title = "Northside Design Meetup",
        startAt = LocalDateTime(2026, 10, 24, 18, 30).toInstant(zone),
        endAt = LocalDateTime(2026, 10, 24, 21, 0).toInstant(zone),
        timeZone = zone,
        location = "The Foundry, 44 Bridge St",
        notes = "Talks · Drinks · Portfolio night",
        reminderMinutesBeforeStart = 30,
        androidCalendarId = "1",
        androidEventId = "77",
        createdAt = LocalDateTime(2026, 10, 13, 9, 31).toInstant(zone),
    )

    private val wordCard = VocabularyCard(
        term = "skepticism",
        definition = "An attitude of doubting whether something is true or useful.",
        partOfSpeech = "noun",
        pronunciation = "/ˈskɛp.tɪ.sɪ.zəm/",
        example = "Her skepticism about the plan was justified.",
    )
    private val sentence = "The proposal was met with considerable skepticism from the board."

    // ---- The screens -----------------------------------------------------------------------

    /** The event poster that the app draws for its onboarding sample, as the "screenshot". */
    @Test
    fun sampleEvent() {
        val uri = sampleUri(SampleKind.Event)
        val folder = File(context.filesDir, "videoshots").apply { mkdirs() }
        context.contentResolver.openInputStream(Uri.parse(uri)).use { input ->
            File(folder, "sample-event.png").outputStream().use { output -> requireNotNull(input).copyTo(output) }
        }
    }

    @Test
    fun analyzing() {
        val uri = sampleUri(SampleKind.Event)
        shot("analyzing", before = { Thread.sleep(IMAGE_WAIT_MS) }) {
            PreviewScreen(PreviewUiState(screenshotUri = uri, analyzing = true), {}, {}, {})
        }
    }

    @Test
    fun reviewEvent() = shot("review-event") {
        DraftScreen(
            uiState = CalendarDraftUiState(
                draft = eventDraft,
                calendars = calendars,
                selectedCalendarId = "1",
                permission = CalendarPermissionState.Granted,
            ),
            onBack = {},
            onDraftChange = {},
            onStartChange = { _, _ -> },
            onToggleMore = {},
            onToggleScreenshot = {},
            onTimeZoneSheetOpen = {},
            onTimeZoneSheetDismiss = {},
            onTimeZoneChosen = {},
            onCalendarChosen = {},
            onConfirm = {},
            onDiscardRequest = {},
            onDiscardDismiss = {},
            onDiscardConfirm = {},
            onPermissionRetry = {},
            now = now,
            kindSwitcher = { kindChips(AnalysisKind.Calendar, listOf(AnalysisKind.Place)) },
        )
    }

    /** The saved event, with the toast the app shows over it after "Create event". */
    @Test
    fun savedEvent() {
        compose.mainClock.autoAdvance = false
        shot("saved-event", before = { compose.mainClock.advanceTimeBy(TOAST_IN_MS) }) {
            Box(modifier = Modifier.fillMaxSize()) {
                CalendarItemDetailScreen(uiState = SavedItemDetailUiState(item = savedEvent, loading = false))
                RemnaToastHost(
                    message = RemnaToastMessage("Event saved to Personal", RemnaToastTone.Success),
                    onDismiss = {},
                )
            }
        }
    }

    @Test
    fun reviewWord() = shot("review-word") {
        ReviewWordScreen(uiState = ReviewWordUiState(sourceSentence = sentence, card = wordCard))
    }

    @Test
    fun reviewPlace() = shot("review-place") {
        ReviewPlaceScreen(
            uiState = ReviewPlaceUiState(
                draft = PlaceDraft(
                    candidates = listOf(
                        PlaceCard(
                            name = "Tiny Roast",
                            address = "12 Lake Street, Northside",
                            note = "Flat white, window seat. Good for slow mornings.",
                        ),
                    ),
                ),
            ),
            kindSwitcher = { kindChips(AnalysisKind.Place, emptyList()) },
        )
    }

    @Test
    fun reviewContact() = shot("review-contact") {
        ReviewContactScreen(
            uiState = ReviewContactUiState(
                draft = ContactDraft(
                    candidates = listOf(
                        ContactCard(
                            name = "Mai Tran",
                            company = "Northside Studio",
                            jobTitle = "Product Designer",
                            phones = listOf("+1 555 0142"),
                            emails = listOf("mai.tran@example.com"),
                        ),
                    ),
                ),
            ),
            kindSwitcher = { kindChips(AnalysisKind.Contact, emptyList()) },
        )
    }

    @Test
    fun reviewTask() = shot("review-task") {
        ReviewTaskScreen(
            uiState = ReviewTaskUiState(
                draft = TaskDraft(
                    listOf(
                        TaskCard(
                            title = "Send the report to Linh",
                            dueDate = "2026-10-16",
                            dueTime = "17:00",
                            note = "She asked for it before Friday evening.",
                        ),
                    ),
                    timeZone = zone.id,
                ),
            ),
            now = now,
            kindSwitcher = { kindChips(AnalysisKind.Task, listOf(AnalysisKind.Reminder)) },
        )
    }

    @Test
    fun reviewNote() = shot("review-note") {
        ReviewNoteScreen(
            uiState = ReviewNoteUiState(
                draft = NoteDraft(
                    title = "Overnight oats",
                    text = "½ cup rolled oats\n½ cup milk\n1 tbsp chia seeds\nMix, then chill overnight.",
                    links = listOf("https://example.com/overnight-oats"),
                ),
            ),
            kindSwitcher = { kindChips(AnalysisKind.Note, emptyList()) },
        )
    }

    /** The kind stickers of the intro, each one as a PNG with a clear background. */
    @Test
    fun stickers() {
        var art: KindStickerArt? = null
        var density: Density? = null
        compose.setContent {
            art = rememberKindStickerArt()
            density = LocalDensity.current
        }
        compose.waitForIdle()

        val folder = File(context.filesDir, "videoshots/stickers").apply { mkdirs() }
        KindSticker.entries.forEach { kind ->
            val box = requireNotNull(art).boxOf(kind)
            val height = (STICKER_WIDTH * box.height / box.width).roundToInt()
            val image = ImageBitmap(STICKER_WIDTH, height)
            CanvasDrawScope().draw(
                density = requireNotNull(density),
                layoutDirection = LayoutDirection.Ltr,
                canvas = Canvas(image),
                size = Size(STICKER_WIDTH.toFloat(), height.toFloat()),
            ) {
                with(requireNotNull(art)) {
                    placeSticker(kind, left = 0f, top = 0f, width = STICKER_WIDTH.toFloat(), shadow = false)
                }
            }
            File(folder, "${kind.name.lowercase()}.png").outputStream().use { output ->
                image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, output)
            }
        }
    }

    // ---- Helpers ---------------------------------------------------------------------------

    @Composable
    private fun kindChips(current: AnalysisKind, chips: List<AnalysisKind>) = KindSwitcherContent(
        uiState = KindSwitcherUiState(
            choices = KindChoices(
                current = current,
                chips = chips,
                more = AnalysisKind.entries.filter { it != current && it !in chips },
            ),
            visible = true,
        ),
        onKindClick = {},
        onMoreClick = {},
        onMoreDismiss = {},
        onAskConfirm = {},
        onAskDismiss = {},
    )

    private fun sampleUri(kind: SampleKind): String = runBlocking {
        val samples = AndroidSampleScreenshots(context, sampleClock, Dispatchers.IO)
        (samples.create(kind) as AppResult.Success).data.uri
    }

    private fun shot(name: String, before: () -> Unit = {}, content: @Composable () -> Unit) {
        compose.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(widthDp.dp, heightDp.dp)),
            ) {
                RemnaTheme {
                    Box(modifier = Modifier.fillMaxSize().testTag(SHOT_TAG)) { content() }
                }
            }
        }
        if (compose.mainClock.autoAdvance) compose.waitForIdle()
        before()
        if (compose.mainClock.autoAdvance) compose.waitForIdle()

        val bitmap = compose.onNodeWithTag(SHOT_TAG).captureToImage().asAndroidBitmap()
        val folder = File(context.filesDir, "videoshots").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, output)
        }
    }

    private companion object {
        const val SHOT_TAG = "video-shot"
        const val PNG_QUALITY = 100
        const val IMAGE_WAIT_MS = 1_500L
        const val TOAST_IN_MS = 1_000L
        const val STICKER_WIDTH = 600
    }
}
