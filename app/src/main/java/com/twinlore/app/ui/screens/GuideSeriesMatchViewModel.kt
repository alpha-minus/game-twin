package com.twinlore.app.ui.screens

import androidx.lifecycle.ViewModel
import com.twinlore.app.data.GuideSeriesCatalog
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class GuideSeriesMatchViewModel @Inject constructor(
    private val catalog: GuideSeriesCatalog,
) : ViewModel() {
    val catalogRevision = catalog.revision

    fun match(gameName: String) = catalog.match(gameName)
}
