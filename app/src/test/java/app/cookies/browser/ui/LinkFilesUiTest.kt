package app.cookies.browser.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.cookies.browser.downloads.FileKind
import app.cookies.browser.downloads.PageFile
import app.cookies.browser.ui.theme.CookiesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-mdpi")
class LinkFilesUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun mobileFiltersAndCountedImageSaveKeepDocumentsSeparate() {
        val files = listOf("a.jpg", "b.gif", "c.pdf", "d.mp4").mapIndexed { i, name ->
            PageFile("https://example.org/$name", name,
                listOf(FileKind.IMAGE, FileKind.IMAGE, FileKind.DOCUMENT, FileKind.VIDEO)[i])
        }
        val selected = mutableListOf<String>()
        compose.setContent {
            CookiesTheme(dark = false, reduceMotion = true) {
                Column {
                    LinkFileRows(files, { selected += it.name }, { group -> selected += group.map { it.name } }, { null })
                }
            }
        }
        compose.onNodeWithText("Download 2 images").performClick()
        assertEquals(listOf("a.jpg", "b.gif"), selected)
        compose.onNodeWithText("GIFs").performClick()
        compose.onNodeWithText("c.pdf").assertDoesNotExist()
        compose.onNodeWithText("b.gif").performClick()
        compose.onNodeWithText("PDFs").performClick()
        compose.onNodeWithText("b.gif").assertDoesNotExist()
        compose.onNodeWithText("c.pdf").performClick()
        assertEquals(listOf("a.jpg", "b.gif", "b.gif", "c.pdf"), selected)
    }
}
