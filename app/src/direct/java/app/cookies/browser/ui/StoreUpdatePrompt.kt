package app.cookies.browser.ui

import androidx.compose.runtime.Composable
import app.cookies.browser.BrowserController

/** Only the Google Play edition asks a store about updates (see src/play). Nothing of Google's is in this one. */
@Composable
internal fun StoreUpdatePrompt(@Suppress("UNUSED_PARAMETER") controller: BrowserController) = Unit
