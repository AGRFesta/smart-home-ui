package org.agrfesta.sh.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.AreaMeasurements
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingInterval
import org.agrfesta.sh.ui.api.HeatingMeasurements
import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.HumidityMeasurements
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.area.AreaDetailContent
import org.agrfesta.sh.ui.area.AreaDetailUiState
import org.agrfesta.sh.ui.area.DaySchedule
import org.agrfesta.sh.ui.area.ScheduleChange
import org.agrfesta.sh.ui.area.ScheduleUiState
import org.agrfesta.sh.ui.area.otherDays
import org.agrfesta.sh.ui.area.spansOf
import org.agrfesta.sh.ui.home.ConnectionState
import org.agrfesta.sh.ui.theme.PikestaTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-port-xxhdpi")
@OptIn(ExperimentalTestApi::class)
class AreaDetailContentScreenshotTest {

    @Test
    fun areaDetailContent_schedule() = capture(aDetail())

    @Test
    fun areaDetailContent_schedule_largeFont() = capture(aDetail(), fontScale = 2f)

    @Test
    fun areaDetailContent_heatingOff() = capture(aDetail(heatingActive = false))

    @Test
    fun areaDetailContent_noSchedule() = capture(aDetail(targetTemperature = null))

    @Test
    fun areaDetailContent_scheduleLoading() = capture(aDetail(schedule = ScheduleUiState.Loading))

    @Test
    fun areaDetailContent_scheduleUnavailable() = capture(aDetail(schedule = ScheduleUiState.Unavailable))

    @Test
    fun areaDetailContent_reconnecting() = capture(aDetail(connectionState = ConnectionState.Reconnecting))

    @Test
    fun areaDetailContent_alerts() = capture(aDetail(activeAlerts = listOf("BATTERY_LOW", "NEW_TYPE")))

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-night-xxhdpi")
    fun areaDetailContent_schedule_dark() = capture(aDetail())

    @Test
    @Config(qualifiers = "w360dp-h1000dp-port-xxhdpi")
    fun areaDetailContent_otherDayOpen() = capture(aDetail(), openDay = "Domenica")

    @Test
    fun areaDetailContent_heaterOn() = capture(aDetail(heaterOn = FieldResult.Success(true)))

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-night-xxhdpi")
    fun areaDetailContent_heaterOn_dark() = capture(aDetail(heaterOn = FieldResult.Success(true)))

    @Test
    fun areaDetailContent_heaterUnknown() = capture(aDetail(heaterOn = FieldResult.Failure("unknown state")))

    private fun capture(uiState: AreaDetailUiState, fontScale: Float = 1f, openDay: String? = null) = runComposeUiTest {
        setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                PikestaTheme { Surface { AreaDetailContent(uiState = uiState) } }
            }
        }
        openDay?.let { onNodeWithText(it).performClick() }
        onRoot().captureRoboImage()
    }

    private fun aDetail(
        heatingActive: Boolean = true,
        targetTemperature: Double? = 21.0,
        connectionState: ConnectionState = ConnectionState.Connected,
        schedule: ScheduleUiState = saturdayMorning(),
        activeAlerts: List<String> = listOf("BATTERY_LOW"),
        heaterOn: FieldResult<Boolean?> = FieldResult.Success(null),
    ) = AreaDetailUiState.Success(
        area = Area(
            id = "living-room",
            name = "Soggiorno",
            measurements = AreaMeasurements(
                heating = HeatingMeasurements(
                    currentTemperature = FieldResult.Success(19.5),
                    targetTemperature = FieldResult.Success(targetTemperature),
                    heaterOn = heaterOn
                ),
                humidity = HumidityMeasurements(relative = FieldResult.Success(0.45))
            ),
            activeAlerts = FieldResult.Success(activeAlerts)
        ),
        heatingActive = FieldResult.Success(heatingActive),
        connectionState = connectionState,
        schedule = schedule,
        // As the ViewModel gives it: the target of 21° is the one of the span in progress, until 11:00.
        targetUntil = ScheduleChange(daysAhead = 0, time = TimeOfDay(11, 0))
            .takeIf { heatingActive && targetTemperature != null && schedule is ScheduleUiState.Loaded }
    )

    private fun saturdayMorning(): ScheduleUiState.Loaded {
        val weekend = listOf(Weekday.SATURDAY, Weekday.SUNDAY)
        val workdays = listOf(Weekday.MONDAY, Weekday.TUESDAY, Weekday.WEDNESDAY, Weekday.THURSDAY, Weekday.FRIDAY)
        val schedule = HeatingSchedule(
            defaultTemperature = 19.0,
            intervals = listOf(
                HeatingInterval(17.0, TimeOfDay(23, 0), TimeOfDay(7, 0), listOf(Weekday.FRIDAY)),
                HeatingInterval(21.0, TimeOfDay(8, 30), TimeOfDay(11, 0), weekend),
                HeatingInterval(20.0, TimeOfDay(6, 0), TimeOfDay(8, 0), workdays),
                HeatingInterval(21.0, TimeOfDay(18, 30), TimeOfDay(22, 0), workdays)
            )
        )
        val today = DaySchedule(Weekday.SATURDAY, schedule.spansOf(Weekday.SATURDAY))
        return ScheduleUiState.Loaded(
            today = today,
            inProgress = today.spans.first { TimeOfDay(9, 15) in it },
            otherDays = Weekday.SATURDAY.otherDays().map { DaySchedule(it, schedule.spansOf(it)) },
            nextChange = null,
            now = TimeOfDay(9, 15)
        )
    }
}
