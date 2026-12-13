package org.agrfesta.sh.ui.navigation

import kotlinx.coroutines.CoroutineScope
import org.agrfesta.sh.ui.area.AreaDetailViewModel

/** The [CoroutineScope] lasts as long as the detail stays open: each opening has its own ViewModel. */
fun interface AreaDetailViewModelFactory {
    fun create(areaId: String, scope: CoroutineScope): AreaDetailViewModel
}
