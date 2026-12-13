package org.agrfesta.sh.ui

import org.agrfesta.sh.ui.api.AreaApiClient
import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.HomeStreamApiClient
import org.agrfesta.sh.ui.platform.TokenRepository
import org.agrfesta.sh.ui.platform.WeekClock

data class AppDependencies(
    val tokenRepository: TokenRepository,
    val homeStreamApiClient: HomeStreamApiClient,
    val heatingApiClient: HeatingApiClient,
    val areaApiClient: AreaApiClient,
    val weekClock: WeekClock,
)
