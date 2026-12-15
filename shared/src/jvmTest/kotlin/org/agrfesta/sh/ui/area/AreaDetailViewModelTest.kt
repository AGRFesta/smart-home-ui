package org.agrfesta.sh.ui.area

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.AreaApiClient
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.HeatingInterval
import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.HeatingScheduleResult
import org.agrfesta.sh.ui.api.HomeStreamApiClient
import org.agrfesta.sh.ui.api.HomeStreamEvent
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.home.ConnectionState
import org.agrfesta.sh.ui.home.HomeUiState
import org.agrfesta.sh.ui.home.HomeViewModel
import org.agrfesta.sh.ui.home.aGlobalState
import org.agrfesta.sh.ui.home.aHeatingMeasurements
import org.agrfesta.sh.ui.home.aHomeResponse
import org.agrfesta.sh.ui.home.anArea
import org.agrfesta.sh.ui.home.anAreaMeasurements
import org.agrfesta.sh.ui.platform.TokenRepository
import org.agrfesta.sh.ui.platform.WeekMoment

@OptIn(ExperimentalCoroutinesApi::class)
class AreaDetailViewModelTest {

    // The clock and the stream never end: the tests run the pending work without waiting for an idle scope.
    private val testScope = TestScope(StandardTestDispatcher())
    private val stream = MutableSharedFlow<HomeStreamEvent>(extraBufferCapacity = 10)
    private val connectionDrops = CompletableDeferred<Unit>()
    private val homeStreamApiClient = mockk<HomeStreamApiClient>().also {
        every { it.streamHome("test-token") } returns merge(
            stream,
            flow { connectionDrops.await(); throw RuntimeException("Connection lost") }
        )
    }
    private val areaApiClient = mockk<AreaApiClient>().also {
        coEvery { it.fetchHeatingSchedule(any(), any()) } coAnswers {
            CompletableDeferred<HeatingScheduleResult>().await()
        }
    }
    private val tokenRepository = mockk<TokenRepository>().also { every { it.getToken() } returns "test-token" }
    private val homeViewModel =
        HomeViewModel(homeStreamApiClient, mockk<HeatingApiClient>(), tokenRepository, testScope)
    private var now = WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15))

    @Test
    fun `the values of the area are available while the schedule is loading`() {
        // Given
        val livingRoom = aLivingRoom(temperature = 19.5)
        dashboardShows(anArea(id = "another-area"), livingRoom)

        // When
        val viewModel = openDetail()

        // Then
        val state = assertIs<AreaDetailUiState.Success>(viewModel.uiState.value)
        state.area shouldBe livingRoom
        state.schedule shouldBe ScheduleUiState.Loading
    }

    @Test
    fun `the schedule of today and of the other days is available when the backend answers`() {
        // Given
        dashboardShows(aLivingRoom())
        val schedule = HeatingSchedule(
            defaultTemperature = 19.0,
            intervals = listOf(
                HeatingInterval(21.0, TimeOfDay(8, 30), TimeOfDay(11, 0), listOf(Weekday.SATURDAY, Weekday.SUNDAY))
            )
        )
        coEvery { areaApiClient.fetchHeatingSchedule("test-token", "living-room") } returns
            HeatingScheduleResult.Success(schedule)
        now = WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15))

        // When
        val viewModel = openDetail()

        // Then
        val loaded = assertIs<ScheduleUiState.Loaded>(viewModel.schedule())
        val weekend = listOf(
            ScheduleSpan(TimeOfDay(0, 0), TimeOfDay(8, 30), 19.0),
            ScheduleSpan(TimeOfDay(8, 30), TimeOfDay(11, 0), 21.0),
            ScheduleSpan(TimeOfDay(11, 0), TimeOfDay(24, 0), 19.0)
        )
        loaded.today shouldBe DaySchedule(Weekday.SATURDAY, weekend)
        loaded.inProgress shouldBe ScheduleSpan(TimeOfDay(8, 30), TimeOfDay(11, 0), 21.0)
        loaded.otherDays.map { it.day } shouldBe Weekday.SATURDAY.otherDays()
        loaded.otherDays.first().spans shouldBe weekend
        loaded.otherDays.last().spans shouldBe listOf(ScheduleSpan(TimeOfDay(0, 0), TimeOfDay(24, 0), 19.0))
    }

    @Test
    fun `an event of the stream updates the values and keeps the schedule, without reading it again`() {
        // Given
        backendReturnsASchedule()
        dashboardShows(aLivingRoom(temperature = 19.5))
        val viewModel = openDetail()
        val scheduleBefore = assertIs<ScheduleUiState.Loaded>(viewModel.schedule())

        // When
        streamSends(aLivingRoom(temperature = 20.0))

        // Then
        val state = assertIs<AreaDetailUiState.Success>(viewModel.uiState.value)
        state.area shouldBe aLivingRoom(temperature = 20.0)
        state.schedule shouldBe scheduleBefore
        coVerify(exactly = 1) { areaApiClient.fetchHeatingSchedule(any(), any()) }
    }

    @Test
    fun `a failure concerns the schedule only, and the values of the area stay`() {
        // Given
        dashboardShows(aLivingRoom())
        coEvery { areaApiClient.fetchHeatingSchedule(any(), any()) } throws RuntimeException("Network error")

        // When
        val viewModel = openDetail()

        // Then
        val state = assertIs<AreaDetailUiState.Success>(viewModel.uiState.value)
        state.schedule shouldBe ScheduleUiState.Unavailable
        state.area shouldBe aLivingRoom()
    }

    @Test
    fun `the schedule is unavailable when the backend does not answer in time`() {
        // Given
        dashboardShows(aLivingRoom())
        coEvery { areaApiClient.fetchHeatingSchedule(any(), any()) } coAnswers {
            CompletableDeferred<HeatingScheduleResult>().await()
        }
        val viewModel = openDetail()

        // When
        testScope.advanceTimeBy(1.minutes)

        // Then
        viewModel.schedule() shouldBe ScheduleUiState.Unavailable
    }

    @Test
    fun `retrying after a failure waits again, then gives the schedule`() {
        // Given
        dashboardShows(aLivingRoom())
        val retryResponse = CompletableDeferred<HeatingScheduleResult>()
        coEvery { areaApiClient.fetchHeatingSchedule(any(), any()) } throws
            RuntimeException("Network error") coAndThen { retryResponse.await() }
        val viewModel = openDetail()

        // When
        viewModel.retrySchedule()
        testScope.runCurrent()

        // Then
        viewModel.schedule() shouldBe ScheduleUiState.Loading

        // When
        retryResponse.complete(
            HeatingScheduleResult.Success(HeatingSchedule(defaultTemperature = 18.0, intervals = emptyList()))
        )
        testScope.runCurrent()

        // Then
        assertIs<ScheduleUiState.Loaded>(viewModel.schedule()).inProgress.temperature shouldBe 18.0
    }

    @Test
    fun `a rejected token closes the stream and asks for the access once`() {
        // Given
        dashboardShows(aLivingRoom())
        coEvery { areaApiClient.fetchHeatingSchedule(any(), any()) } returns HeatingScheduleResult.Unauthorized
        val accessRequests = collect(homeViewModel.unauthorizedEvent)

        // When
        openDetail()

        // Then
        homeViewModel.uiState.value shouldBe HomeUiState.Unauthorized
        accessRequests.size shouldBe 1

        // When
        stream.tryEmit(HomeStreamEvent.Unauthorized)
        testScope.runCurrent()

        // Then
        accessRequests.size shouldBe 1
    }

    @Test
    fun `a missing token asks for the access`() {
        // Given
        dashboardShows(aLivingRoom())
        val accessRequests = collect(homeViewModel.unauthorizedEvent)
        every { tokenRepository.getToken() } returns null

        // When
        openDetail()

        // Then
        accessRequests.size shouldBe 1
    }

    @Test
    fun `the detail closes when the backend no longer finds the area`() {
        // Given
        dashboardShows(aLivingRoom())
        coEvery { areaApiClient.fetchHeatingSchedule(any(), any()) } returns HeatingScheduleResult.AreaNotFound

        // When
        val viewModel = openDetail()

        // Then
        collect(viewModel.closeEvent).size shouldBe 1
    }

    @Test
    fun `the detail closes when the stream no longer has the area, but not while it waits for the first event`() {
        // Given
        homeViewModel.connectStream()
        val viewModel = openDetail()
        val closeRequests = collect(viewModel.closeEvent)
        viewModel.uiState.value shouldBe AreaDetailUiState.Loading
        closeRequests.size shouldBe 0

        // When
        streamSends(aLivingRoom())

        // Then
        closeRequests.size shouldBe 0

        // When
        streamSends(anArea(id = "another-area"))

        // Then
        closeRequests.size shouldBe 1
    }

    @Test
    fun `the span in progress follows the clock, and at midnight today becomes the next day`() {
        // Given
        dashboardShows(aLivingRoom())
        coEvery { areaApiClient.fetchHeatingSchedule(any(), any()) } returns HeatingScheduleResult.Success(
            HeatingSchedule(
                defaultTemperature = 19.0,
                intervals = listOf(
                    HeatingInterval(21.0, TimeOfDay(8, 30), TimeOfDay(11, 0), listOf(Weekday.SATURDAY))
                )
            )
        )
        now = WeekMoment(Weekday.SATURDAY, TimeOfDay(10, 59))
        val viewModel = openDetail()
        assertIs<ScheduleUiState.Loaded>(viewModel.schedule()).inProgress.start shouldBe TimeOfDay(8, 30)

        // When
        clockReaches(WeekMoment(Weekday.SATURDAY, TimeOfDay(11, 0)))

        // Then
        assertIs<ScheduleUiState.Loaded>(viewModel.schedule()).inProgress shouldBe
            ScheduleSpan(TimeOfDay(11, 0), TimeOfDay(24, 0), 19.0)

        // When
        clockReaches(WeekMoment(Weekday.SUNDAY, TimeOfDay(0, 0)))

        // Then
        val sunday = assertIs<ScheduleUiState.Loaded>(viewModel.schedule())
        sunday.today.day shouldBe Weekday.SUNDAY
        sunday.inProgress shouldBe ScheduleSpan(TimeOfDay(0, 0), TimeOfDay(24, 0), 19.0)
        sunday.otherDays.first().day shouldBe Weekday.MONDAY
    }

    @Test
    fun `retrying twice in a row sends one request`() {
        // Given
        dashboardShows(aLivingRoom())
        coEvery { areaApiClient.fetchHeatingSchedule(any(), any()) } throws
            RuntimeException("Network error") coAndThen { CompletableDeferred<HeatingScheduleResult>().await() }
        val viewModel = openDetail()

        // When
        viewModel.retrySchedule()
        testScope.runCurrent()
        viewModel.retrySchedule()
        testScope.runCurrent()

        // Then
        coVerify(exactly = 2) { areaApiClient.fetchHeatingSchedule(any(), any()) }
    }

    @Test
    fun `the detail has the state of the heating and of the connection`() {
        // Given
        homeViewModel.connectStream()
        testScope.runCurrent()
        val heatingOn = aHomeResponse().copy(
            globalState = aGlobalState(heatingActive = FieldResult.Success(true)),
            areas = listOf(aLivingRoom())
        )
        stream.tryEmit(HomeStreamEvent.Data(heatingOn))
        testScope.runCurrent()

        // When
        val viewModel = openDetail()

        // Then
        val connected = assertIs<AreaDetailUiState.Success>(viewModel.uiState.value)
        connected.heatingActive shouldBe FieldResult.Success(true)
        connected.connectionState shouldBe ConnectionState.Connected

        // When
        connectionDrops.complete(Unit)
        testScope.runCurrent()

        // Then
        val reconnecting = assertIs<AreaDetailUiState.Success>(viewModel.uiState.value)
        reconnecting.connectionState shouldBe ConnectionState.Reconnecting
        reconnecting.area shouldBe aLivingRoom()
    }

    @Test
    fun `the detail shows the error of the first connection, as the dashboard does`() {
        // Given
        connectionDrops.complete(Unit)
        homeViewModel.connectStream()
        testScope.runCurrent()

        // When
        val viewModel = openDetail()

        // Then
        viewModel.uiState.value shouldBe AreaDetailUiState.Error("Connection lost")
    }

    @Test
    fun `the target lasts until the next change, while heating is active and the target is the one of the schedule`() {
        // Given
        backendReturns(aWeekendSchedule)
        now = WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15))
        dashboardShows(aLivingRoom(target = FieldResult.Success(21.0)), heatingActive = FieldResult.Success(true))

        // When
        val viewModel = openDetail()

        // Then
        val state = assertIs<AreaDetailUiState.Success>(viewModel.uiState.value)
        state.targetUntil shouldBe ScheduleChange(daysAhead = 0, time = TimeOfDay(11, 0))
    }

    @Test
    fun `the end of the target is not known when heating is not active, the schedule is missing or the target is another`() {
        // Given
        now = WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15))
        val heatingOn = FieldResult.Success(true)
        val scheduleTarget = FieldResult.Success(21.0)
        val neverAnswers: suspend () -> HeatingScheduleResult = { CompletableDeferred<HeatingScheduleResult>().await() }
        val fails: suspend () -> HeatingScheduleResult = { throw RuntimeException("Network error") }
        val answers: suspend () -> HeatingScheduleResult = { HeatingScheduleResult.Success(aWeekendSchedule) }
        val cases = listOf(
            Triple(FieldResult.Success(false), scheduleTarget, answers) to "heating off",
            Triple(FieldResult.Failure("error"), scheduleTarget, answers) to "heating state unreadable",
            Triple(heatingOn, scheduleTarget, neverAnswers) to "schedule loading",
            Triple(heatingOn, scheduleTarget, fails) to "schedule unavailable",
            Triple(heatingOn, FieldResult.Failure("error"), answers) to "target unreadable",
            Triple(heatingOn, FieldResult.Success(22.0), answers) to "target other than the schedule"
        )

        cases.forEach { (case, clue) ->
            val (heatingActive, target, schedule) = case
            withClue(clue) {
                coEvery { areaApiClient.fetchHeatingSchedule(any(), any()) } coAnswers { schedule() }
                dashboardShows(aLivingRoom(target = target), heatingActive = heatingActive)

                // When
                val viewModel = openDetail()

                // Then
                assertIs<AreaDetailUiState.Success>(viewModel.uiState.value).targetUntil shouldBe null
            }
        }
    }

    @Test
    fun `when the change comes, the new target lasts until the next one`() {
        // Given
        backendReturns(aWeekendSchedule)
        now = WeekMoment(Weekday.SATURDAY, TimeOfDay(10, 59))
        val heatingOn = FieldResult.Success(true)
        dashboardShows(aLivingRoom(target = FieldResult.Success(21.0)), heatingActive = heatingOn)
        val viewModel = openDetail()
        assertIs<AreaDetailUiState.Success>(viewModel.uiState.value).targetUntil shouldBe
            ScheduleChange(daysAhead = 0, time = TimeOfDay(11, 0))

        // When
        clockReaches(WeekMoment(Weekday.SATURDAY, TimeOfDay(11, 0)))
        streamSends(aLivingRoom(target = FieldResult.Success(19.0)), heatingActive = heatingOn)

        // Then
        assertIs<AreaDetailUiState.Success>(viewModel.uiState.value).targetUntil shouldBe
            ScheduleChange(daysAhead = 1, time = TimeOfDay(8, 30))
    }

    @Test
    fun `the schedule has the time of today, and follows the clock`() {
        // Given
        backendReturnsASchedule()
        dashboardShows(aLivingRoom())
        now = WeekMoment(Weekday.SATURDAY, TimeOfDay(12, 0))
        val viewModel = openDetail()
        assertIs<ScheduleUiState.Loaded>(viewModel.schedule()).now shouldBe TimeOfDay(12, 0)

        // When
        clockReaches(WeekMoment(Weekday.SATURDAY, TimeOfDay(12, 30)))

        // Then
        assertIs<ScheduleUiState.Loaded>(viewModel.schedule()).now shouldBe TimeOfDay(12, 30)
    }

    // 17° on Friday from 23:00 to 07:00, 21° on Saturday and Sunday from 08:30 to 11:00, 19° otherwise.
    private val aWeekendSchedule = HeatingSchedule(
        defaultTemperature = 19.0,
        intervals = listOf(
            HeatingInterval(17.0, TimeOfDay(23, 0), TimeOfDay(7, 0), listOf(Weekday.FRIDAY)),
            HeatingInterval(21.0, TimeOfDay(8, 30), TimeOfDay(11, 0), listOf(Weekday.SATURDAY, Weekday.SUNDAY))
        )
    )

    private fun backendReturns(schedule: HeatingSchedule) {
        coEvery { areaApiClient.fetchHeatingSchedule(any(), any()) } returns HeatingScheduleResult.Success(schedule)
    }

    private fun AreaDetailViewModel.schedule() = assertIs<AreaDetailUiState.Success>(uiState.value).schedule

    private fun backendReturnsASchedule() = backendReturns(HeatingSchedule(defaultTemperature = 19.0, intervals = emptyList()))

    private fun <T> collect(flow: Flow<T>) = mutableListOf<T>().also { received ->
        testScope.launch { flow.collect { received += it } }
        testScope.runCurrent()
    }

    private fun clockReaches(moment: WeekMoment) {
        now = moment
        testScope.advanceTimeBy(1.minutes)
        testScope.runCurrent()
    }

    private fun aLivingRoom(
        temperature: Double = 19.5,
        target: FieldResult<Double?> = FieldResult.Success(null),
    ) = anArea(
        id = "living-room",
        name = "Soggiorno",
        measurements = anAreaMeasurements(
            heating = aHeatingMeasurements(
                currentTemperature = FieldResult.Success(temperature),
                targetTemperature = target
            )
        )
    )

    private fun dashboardShows(vararg areas: Area, heatingActive: FieldResult<Boolean> = FieldResult.Success(false)) {
        homeViewModel.connectStream()
        testScope.runCurrent()
        streamSends(*areas, heatingActive = heatingActive)
    }

    private fun streamSends(vararg areas: Area, heatingActive: FieldResult<Boolean> = FieldResult.Success(false)) {
        val home = aHomeResponse().copy(globalState = aGlobalState(heatingActive = heatingActive), areas = areas.toList())
        stream.tryEmit(HomeStreamEvent.Data(home))
        testScope.runCurrent()
    }

    private fun openDetail() = AreaDetailViewModel(
        areaId = "living-room",
        homeUiState = homeViewModel.uiState,
        areaApiClient = areaApiClient,
        tokenRepository = tokenRepository,
        clock = { now },
        onTokenRejected = homeViewModel::rejectToken,
        scope = testScope
    ).also { testScope.runCurrent() }
}
