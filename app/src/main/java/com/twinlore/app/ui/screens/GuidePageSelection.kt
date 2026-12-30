package com.twinlore.app.ui.screens

import com.twinlore.app.data.library.TocEntry

// Keep every anchor on each selected page in the original table-of-contents order.
internal fun List<TocEntry>.forGuidePages(urls: Set<String>): List<TocEntry> =
    filter { it.savedHref in urls }
