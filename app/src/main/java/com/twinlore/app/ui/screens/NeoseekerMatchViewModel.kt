package com.twinlore.app.ui.screens

import androidx.lifecycle.ViewModel
import com.twinlore.app.data.NeoseekerWalkthroughCatalog
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class NeoseekerMatchViewModel @Inject constructor(
    private val catalog: NeoseekerWalkthroughCatalog,
) : ViewModel() {
    fun match(gameName: String) = catalog.match(gameName)
}
