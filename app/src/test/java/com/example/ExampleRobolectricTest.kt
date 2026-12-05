package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.ScriptRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Prompter Pro", appName)
    }

    @Test
    fun `test script word count calculation`() {
        val script = "Welcome to Prompter Pro! [PAUSE 2s] This is a test script ## Heading with words."
        val count = ScriptRepository.calculateWordCount(script)
        assertEquals(12, count)
    }
}
