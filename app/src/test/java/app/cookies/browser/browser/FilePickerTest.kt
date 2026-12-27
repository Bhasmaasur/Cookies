package app.cookies.browser.browser

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Files for a page to upload: as many as the page takes, of the kinds it takes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class FilePickerTest {
    private fun uri(n: Int) = Uri.parse("content://com.android.providers.downloads.documents/document/$n")

    @Before fun endings() {
        shadowOf(MimeTypeMap.getSingleton()).run {
            addExtensionMimeTypeMapping("zip", "application/zip"); addExtensionMimeTypeMapping("apk", "application/vnd.android.package-archive")
            addExtensionMimeTypeMapping("png", "image/png")
        }
    }

    @Test fun severalFilesOnlyWhereThePageTakesSeveral() {
        assertTrue(FilePicker.request(null, several = true).getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false))
        assertFalse(FilePicker.request(null, several = false).getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, true))
    }

    @Test fun everyPickedFileComesBack() {
        val several = Intent().apply { clipData = ClipData.newRawUri("", uri(1)).apply { addItem(ClipData.Item(uri(2))); addItem(ClipData.Item(uri(3))) } }
        assertArrayEquals(arrayOf(uri(1), uri(2), uri(3)), FilePicker.answer(Activity.RESULT_OK, several))
        assertArrayEquals(arrayOf(uri(4)), FilePicker.answer(Activity.RESULT_OK, Intent().setData(uri(4))))
        // Some file apps name the first one twice.
        val both = Intent().setData(uri(1)).apply { clipData = ClipData.newRawUri("", uri(1)).apply { addItem(ClipData.Item(uri(2))) } }
        assertArrayEquals(arrayOf(uri(1), uri(2)), FilePicker.answer(Activity.RESULT_OK, both))
        assertNull(FilePicker.answer(Activity.RESULT_CANCELED, several)); assertNull(FilePicker.answer(Activity.RESULT_OK, null)); assertNull(FilePicker.answer(Activity.RESULT_OK, Intent()))
    }

    @Test fun theKindsThePageTakes() {
        val i = FilePicker.request(arrayOf(".zip", ".apk,.ZIP"), true)
        assertEquals("*/*", i.type); assertEquals(Intent.ACTION_GET_CONTENT, i.action)
        assertArrayEquals(arrayOf("application/zip", "application/vnd.android.package-archive"), i.getStringArrayExtra(Intent.EXTRA_MIME_TYPES))
        assertEquals("application/pdf", FilePicker.request(arrayOf("application/pdf"), false).type)
        // One ending the phone doesn't know: everything shows, or that file couldn't be chosen.
        for (all in listOf(arrayOf(".zip", ".qwertz"), arrayOf(""), arrayOf("image/png", "*/*"), arrayOf("nonsense"), null)) {
            assertEquals("*/*", FilePicker.request(all, true).type); assertNull(FilePicker.request(all, true).getStringArrayExtra(Intent.EXTRA_MIME_TYPES))
        }
    }

    /** The photo picker's files change their date between two looks, and WebView stops such an upload. */
    @Test fun picturesComeFromTheFilesApp() {
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, FilePicker.request(arrayOf("image/*"), true).action)
        assertEquals("image/*", FilePicker.request(arrayOf("image/*"), true).type)
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, FilePicker.request(arrayOf(".png", "video/*"), true).action)
        assertEquals(Intent.ACTION_GET_CONTENT, FilePicker.request(arrayOf("image/*", ".zip"), true).action)
    }
}
