package org.agrfesta.sh.ui.navigation

object Routes {
    const val HOME = "home"
    const val AUTH = "auth"

    const val AREA_ID = "areaId"
    const val AREA_DETAIL = "areas/{$AREA_ID}"

    fun areaDetail(areaId: String) = "areas/$areaId"
}
