package org.agrfesta.sh.ui.area

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeSingleton
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingInterval
import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.home.ConnectionState
import org.agrfesta.sh.ui.home.aHeatingMeasurements
import org.agrfesta.sh.ui.home.aHumidityMeasurements
import org.agrfesta.sh.ui.home.anArea
import org.agrfesta.sh.ui.home.anAreaMeasurements
import org.agrfesta.sh.ui.theme.PikestaTheme

@OptIn(ExperimentalTestApi::class)
class AreaDetailContentTest {

    @Test
    fun `should show the name, the humidity and the temperature of the area`() = runComposeUiTest {
        // Given
        val livingRoom = anArea(
            name = "Soggiorno",
            measurements = anAreaMeasurements(
                heating = aHeatingMeasurements(currentTemperature = FieldResult.Success(19.5)),
                humidity = aHumidityMeasurements(relative = FieldResult.Success(0.45))
            )
        )

        // When
        setContent { AreaDetailContent(uiState = aDetail(area = livingRoom)) }

        // Then
        onNodeWithText("Soggiorno").assertIsDisplayed()
        onNodeWithText("45%").assertIsDisplayed()
        onNodeWithText("19.5°").assertIsDisplayed()
    }

    @Test
    fun `should show the arrow before the target without reading it`() = runComposeUiTest {
        // Given
        val area = anArea(
            measurements = anAreaMeasurements(
                heating = aHeatingMeasurements(
                    currentTemperature = FieldResult.Success(19.5),
                    targetTemperature = FieldResult.Success(21.0)
                )
            )
        )

        // When
        setContent { AreaDetailContent(uiState = aDetail(area = area, heatingActive = FieldResult.Success(true))) }

        // Then
        onNodeWithText("21.0°", useUnmergedTree = true).assertIsDisplayed()
        onAllNodes(hasText("→", substring = true), useUnmergedTree = true).fetchSemanticsNodes().size shouldBe 0
    }

    @Test
    fun `should name each alert by its text alone, and nothing when there is none`() = runComposeUiTest {
        // Given
        val cases = listOf(
            FieldResult.Success(emptyList<String>()) to emptyList(),
            FieldResult.Success(listOf("BATTERY_LOW")) to listOf("Batteria scarica"),
            FieldResult.Success(listOf("NEW_TYPE")) to listOf("Altra allerta"),
            FieldResult.Success(listOf("BATTERY_LOW", "NEW_TYPE")) to listOf("Batteria scarica", "Altra allerta"),
            FieldResult.Failure("alert store unavailable") to listOf("Allerte non disponibili")
        )
        var uiState by mutableStateOf(aDetail())
        setContent { AreaDetailContent(uiState = uiState) }

        cases.forEach { (activeAlerts, expectedTexts) ->
            withClue(activeAlerts) {
                // When
                uiState = aDetail(area = anArea(activeAlerts = activeAlerts))
                waitForIdle()

                // Then
                onAllNodes(hasText("Batteria", substring = true) or hasText("llert", substring = true)).texts() shouldBe
                    expectedTexts
                // The icon next to the text says nothing more.
                onAllNodes(
                    hasContentDescription("Batteria", substring = true) or
                        hasContentDescription("llert", substring = true),
                    useUnmergedTree = true
                ).fetchSemanticsNodes().size shouldBe 0
            }
        }
    }

    @Test
    fun `should show the spans of today, and which one is in progress`() = runComposeUiTest {
        // Given
        val schedule = aWeekendSchedule.loadedOnSaturday(inProgressAt = TimeOfDay(9, 15))

        // When
        setContent { AreaDetailContent(uiState = aDetail(schedule = schedule)) }

        // Then
        onNodeWithText("Oggi, sabato").assertIsDisplayed()
        onAllNodes(hasTestTag("today_span")).texts() shouldBe listOf(
            "00:00 – 07:00 17°",
            "07:00 – 08:30 19°",
            "08:30 – 11:00 21.5°",
            "11:00 – 24:00 19°"
        )
        onAllNodes(hasContentDescription("In corso")).texts() shouldBe listOf("08:30 – 11:00 21.5°")
    }

    @Test
    fun `should list the other six days below today, without a span in progress`() = runComposeUiTest {
        // Given
        val schedule = aWeekendSchedule.loadedOnSaturday(inProgressAt = TimeOfDay(9, 15))

        // When
        setContent { AreaDetailContent(uiState = aDetail(schedule = schedule)) }

        // Then
        onAllNodes(hasTestTag("day_name")).texts() shouldBe
            listOf("Oggi, sabato", "Domenica", "Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì")
        onAllNodes(hasTestTag("other_day_span")).texts().take(4) shouldBe listOf(
            "00:00 – 08:30 19°",
            "08:30 – 11:00 21.5°",
            "11:00 – 24:00 19°",
            "00:00 – 24:00 19°"
        )
        onAllNodes(hasTestTag("other_day_span") and hasContentDescription("In corso")).texts() shouldBe emptyList()
    }

    @Test
    fun `should mark the span in progress only while heating is active, and tell when it is off`() = runComposeUiTest {
        // Given
        val schedule = aWeekendSchedule.loadedOnSaturday(inProgressAt = TimeOfDay(9, 15))
        val note = "Riscaldamento spento: il programma non è in funzione"
        val cases = listOf(
            Triple(FieldResult.Success(true), listOf("08:30 – 11:00 21.5°"), emptyList<String>()),
            Triple(FieldResult.Success(false), emptyList<String>(), listOf(note)),
            Triple(FieldResult.Failure("error"), emptyList<String>(), emptyList<String>())
        )
        var uiState by mutableStateOf(aDetail())
        setContent { AreaDetailContent(uiState = uiState) }

        cases.forEach { (heatingActive, expectedInProgress, expectedNotes) ->
            withClue(heatingActive) {
                // When
                uiState = aDetail(heatingActive = heatingActive, schedule = schedule)
                waitForIdle()

                // Then
                onAllNodes(hasTestTag("today_span")).texts().size shouldBe 4
                onAllNodes(hasContentDescription("In corso")).texts() shouldBe expectedInProgress
                onAllNodes(hasText(note)).texts() shouldBe expectedNotes
            }
        }
    }

    @Test
    fun `should tell that no schedule is in use when the area has no target temperature`() = runComposeUiTest {
        // Given
        val schedule = aWeekendSchedule.loadedOnSaturday(inProgressAt = TimeOfDay(9, 15))
        val noSchedule = "Nessun programma di riscaldamento in uso"
        val cases = listOf(
            FieldResult.Success(21.0) to (4 to emptyList<String>()),
            FieldResult.Success(null) to (0 to listOf(noSchedule)),
            FieldResult.Failure("error") to (4 to emptyList<String>())
        )
        var uiState by mutableStateOf(aDetail())
        setContent { AreaDetailContent(uiState = uiState) }

        cases.forEach { (targetTemperature, expected) ->
            val (expectedSpans, expectedMessages) = expected
            withClue(targetTemperature) {
                // When
                uiState = aDetail(area = anAreaWithTarget(targetTemperature), schedule = schedule)
                waitForIdle()

                // Then
                onAllNodes(hasTestTag("today_span")).texts().size shouldBe expectedSpans
                onAllNodes(hasText(noSchedule)).texts() shouldBe expectedMessages
            }
        }
    }

    @Test
    fun `should show the wait and the failure in the schedule section only`() = runComposeUiTest {
        // Given
        var uiState by mutableStateOf(aDetail(schedule = ScheduleUiState.Loading))

        // When
        setContent { AreaDetailContent(uiState = uiState) }

        // Then
        onNodeWithTag("schedule_loading_indicator").assertIsDisplayed()
        onNodeWithText("Test Area").assertIsDisplayed()
        onNodeWithText("50%").assertIsDisplayed()

        // When
        uiState = aDetail(schedule = ScheduleUiState.Unavailable)

        // Then
        onNodeWithTag("schedule_loading_indicator").assertDoesNotExist()
        onNodeWithText("Programma non disponibile").assertIsDisplayed()
        onNodeWithText("Riprova").assertIsDisplayed()
        onNodeWithText("Test Area").assertIsDisplayed()
        onNodeWithText("50%").assertIsDisplayed()
    }

    @Test
    fun `should ask for the schedule again when the user taps Riprova`() = runComposeUiTest {
        // Given
        var retries = 0
        setContent {
            AreaDetailContent(uiState = aDetail(schedule = ScheduleUiState.Unavailable), onScheduleRetry = { retries++ })
        }

        // When
        onNodeWithText("Riprova").performClick()

        // Then
        retries shouldBe 1
    }

    @Test
    fun `should show the reconnecting indicator and the last values while the connection is lost`() = runComposeUiTest {
        // Given
        var uiState by mutableStateOf(aDetail(connectionState = ConnectionState.Connected))
        setContent { AreaDetailContent(uiState = uiState) }
        onNodeWithTag("reconnecting_indicator").assertDoesNotExist()

        // When
        uiState = aDetail(connectionState = ConnectionState.Reconnecting)

        // Then
        onNodeWithTag("reconnecting_indicator").assertIsDisplayed()
        onNodeWithText("50%").assertIsDisplayed()
    }

    @Test
    fun `should ask to go back when the user taps the back button`() = runComposeUiTest {
        // Given
        var backs = 0
        setContent { AreaDetailContent(uiState = aDetail(), onBack = { backs++ }) }

        // When
        onNodeWithContentDescription("Indietro").performClick()

        // Then
        backs shouldBe 1
    }

    @Test
    fun `should show the wait or the error of the first connection, and still let the user go back`() = runComposeUiTest {
        // Given
        var uiState by mutableStateOf<AreaDetailUiState>(AreaDetailUiState.Loading)

        // When
        setContent { AreaDetailContent(uiState = uiState) }

        // Then
        onNodeWithTag("area_loading_indicator").assertIsDisplayed()
        onNodeWithContentDescription("Indietro").assertIsDisplayed()

        // When
        uiState = AreaDetailUiState.Error("Connection lost")

        // Then
        onNodeWithText("Connection lost").assertIsDisplayed()
        onNodeWithContentDescription("Indietro").assertIsDisplayed()
    }

    @Test
    fun `should align the temperatures of the schedule whatever the digits of the times, with a large font`() = runComposeUiTest {
        // Given
        // "1" is the narrowest digit of the font, "0" the widest.
        val schedule = HeatingSchedule(
            defaultTemperature = 19.0,
            intervals = listOf(
                HeatingInterval(19.0, TimeOfDay(11, 11), TimeOfDay(11, 41), listOf(Weekday.SATURDAY)),
                HeatingInterval(19.0, TimeOfDay(20, 0), TimeOfDay(20, 30), listOf(Weekday.SATURDAY))
            )
        ).loadedOnSaturday(inProgressAt = TimeOfDay(11, 11))

        // When
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                PikestaTheme { AreaDetailContent(uiState = aDetail(schedule = schedule)) }
            }
        }

        // Then
        val todaysTemperatures = onAllNodes(
            hasText("19°") and hasParent(hasTestTag("today_span")),
            useUnmergedTree = true
        ).fetchSemanticsNodes()
        todaysTemperatures.size shouldBe 5
        todaysTemperatures.map { it.positionInRoot.x }.distinct().shouldBeSingleton()
    }

    private val aWeekendSchedule = HeatingSchedule(
        defaultTemperature = 19.0,
        intervals = listOf(
            HeatingInterval(17.0, TimeOfDay(23, 0), TimeOfDay(7, 0), listOf(Weekday.FRIDAY)),
            HeatingInterval(21.5, TimeOfDay(8, 30), TimeOfDay(11, 0), listOf(Weekday.SATURDAY, Weekday.SUNDAY))
        )
    )

    private fun HeatingSchedule.loadedOnSaturday(inProgressAt: TimeOfDay): ScheduleUiState.Loaded {
        val today = DaySchedule(Weekday.SATURDAY, spansOf(Weekday.SATURDAY))
        return ScheduleUiState.Loaded(
            today = today,
            inProgress = today.spans.first { inProgressAt in it },
            otherDays = Weekday.SATURDAY.otherDays().map { DaySchedule(it, spansOf(it)) }
        )
    }

    private fun anAreaWithTarget(targetTemperature: FieldResult<Double?>) = anArea(
        measurements = anAreaMeasurements(heating = aHeatingMeasurements(targetTemperature = targetTemperature))
    )

    private fun aDetail(
        area: Area = anAreaWithTarget(FieldResult.Success(21.0)),
        heatingActive: FieldResult<Boolean> = FieldResult.Success(true),
        connectionState: ConnectionState = ConnectionState.Connected,
        schedule: ScheduleUiState = ScheduleUiState.Loading,
    ) = AreaDetailUiState.Success(
        area = area,
        heatingActive = heatingActive,
        connectionState = connectionState,
        schedule = schedule
    )
}

private fun SemanticsNodeInteractionCollection.texts() =
    fetchSemanticsNodes().map { node -> node.config[SemanticsProperties.Text].joinToString(separator = " ") { it.text } }
