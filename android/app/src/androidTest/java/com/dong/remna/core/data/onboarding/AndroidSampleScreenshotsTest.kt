package com.dong.remna.core.data.onboarding

import android.content.Context
import android.graphics.BitmapFactory
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.domain.language.AppLanguageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * The drawing half of the samples, which needs a real `android.graphics`. The date logic is covered
 * on the JVM by `SampleContentTest`.
 */
@RunWith(AndroidJUnit4::class)
class AndroidSampleScreenshotsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val clock = Clock.fixed(Instant.parse("2026-09-23T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    private val languages = TestLanguages()
    private val samples = AndroidSampleScreenshots(context, clock, languages, Dispatchers.IO)

    /** Both languages: the Vietnamese event is the chat, the English event is the poster. */
    @Test
    fun eachSampleIsAPhoneSizedPngThatCarriesItsKind() = runBlocking {
        AppLanguage.entries.forEach { language ->
            languages.language = language
            SampleKind.entries.forEach { kind ->
                val source = (samples.create(kind) as AppResult.Success).data

                assertEquals(kind, source.sample)
                assertEquals("image/png", source.declaredMimeType)
                val file = File(requireNotNull(source.uri.toUri().path))
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                assertEquals("image/png", bounds.outMimeType)
                assertEquals(1080, bounds.outWidth)
                assertEquals(1920, bounds.outHeight)
            }
        }
    }

    /** The same file name each time, so repeated samples do not fill the cache. */
    @Test
    fun drawingTheSameSampleAgainReusesItsFile() = runBlocking {
        val first = (samples.create(SampleKind.Word) as AppResult.Success).data
        val second = (samples.create(SampleKind.Word) as AppResult.Success).data

        assertEquals(first.uri, second.uri)
    }

    /** The file name carries the language, so a change of language never reuses the other picture. */
    @Test
    fun theFileNameCarriesTheLanguage() = runBlocking {
        val english = (samples.create(SampleKind.Event) as AppResult.Success).data
        languages.language = AppLanguage.Vietnamese
        val vietnamese = (samples.create(SampleKind.Event) as AppResult.Success).data

        assertTrue(english.uri, english.uri.endsWith("/event-en.png"))
        assertTrue(vietnamese.uri, vietnamese.uri.endsWith("/event-vi.png"))
    }

    private class TestLanguages : AppLanguageRepository {
        var language = AppLanguage.English

        override fun current(): AppLanguage = language

        override fun set(language: AppLanguage) {
            this.language = language
        }
    }
}
