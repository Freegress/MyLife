package com.mylife.efficiency.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mylife.efficiency.domain.settings.ThemeMode
import com.mylife.efficiency.ui.screens.tasks.TaskCard
import com.mylife.efficiency.ui.screens.tasks.TaskEditorUiState
import com.mylife.efficiency.ui.theme.AccentPalette
import com.mylife.efficiency.ui.theme.EditorPalette
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditorThemeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun allAccentsKeepTextLegible() {
        for (seed in AccentPalette.all) for (dark in listOf(false, true)) {
            val colors = EditorPalette(Color(seed.argb), dark)
            fun check(fg: Color, bg: Color) {
                val a = fg.compositeOver(bg).luminance()
                val b = bg.luminance()
                val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
                assertTrue("${seed.key}, dark=$dark, contrast=$ratio", ratio >= 4.5f)
            }
            for (base in listOf(colors.start, colors.end)) {
                check(colors.content.copy(alpha = 0.9f), base)
                check(colors.content, colors.cancel.compositeOver(base))
                check(colors.content, colors.glass.compositeOver(base))
            }
            check(colors.content, colors.save.compositeOver(colors.end))
        }
    }

    @Test fun openCardUpdatesWithAccentAndMode() {
        var accent by mutableStateOf<String?>(null)
        var mode by mutableStateOf(ThemeMode.LIGHT)
        compose.setContent {
            EfficiencyTheme(themeMode = mode, accentKey = accent) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(contentAlignment = Alignment.Center) {
                        TaskCard(
                            state = TaskEditorUiState(loading = false), today = LocalDate.now(),
                            onTitle = {}, onPriority = {}, onPanel = {}, onSave = {}, onCancel = {},
                            modifier = Modifier.testTag("editor"),
                        )
                    }
                }
            }
        }
        fun sample(name: String): Color {
            compose.waitForIdle()
            val image = compose.onNodeWithTag("editor").captureToImage()
            if (InstrumentationRegistry.getArguments().getString("editorPreviews") == "true") {
                val context: Context = ApplicationProvider.getApplicationContext()
                File(context.cacheDir, "preview-editor-$name.png").outputStream().use {
                    image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
            return image.toPixelMap()[image.width / 2, image.height / 2]
        }
        val orange = sample("light")
        compose.runOnIdle { accent = "mint" }
        val mint = sample("mint")
        assertNotEquals(orange, mint)
        compose.runOnIdle { mode = ThemeMode.DARK }
        val dark = sample("dark")
        assertTrue(dark.luminance() < mint.luminance())
        compose.runOnIdle { accent = "purple" }
        assertNotEquals(dark, sample("purple"))
    }
}
