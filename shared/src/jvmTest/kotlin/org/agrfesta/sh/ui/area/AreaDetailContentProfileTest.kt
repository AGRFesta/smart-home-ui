package org.agrfesta.sh.ui.area

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingProfile
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.home.ConnectionState
import org.agrfesta.sh.ui.home.aHeatingMeasurements
import org.agrfesta.sh.ui.home.anArea
import org.agrfesta.sh.ui.home.anAreaMeasurements

@OptIn(ExperimentalTestApi::class)
class AreaDetailContentProfileTest {

    @Test
    fun `should show the name of the profile that the area follows, or that it follows none`() = runComposeUiTest {
        // Given
        var uiState by mutableStateOf(aDetail(profile = following(work)))
        setContent { AreaDetailContent(uiState = uiState) }

        listOf(work to "Lavoro", null to "Nessun profilo").forEach { (followed, expectedName) ->
            withClue(expectedName) {
                // When
                uiState = aDetail(profile = following(followed))

                // Then
                onNodeWithText(expectedName).assertIsDisplayed()
            }
        }
    }

    @Test
    fun `should list the profiles in the order of the backend, then none, with the followed one selected`() = runComposeUiTest {
        // Given
        setContent { AreaDetailContent(uiState = aDetail(profile = following(work))) }

        // When
        onNodeWithText("Lavoro").performClick()

        // Then
        onNode(hasText("Profilo di Soggiorno") and inDialog).assertIsDisplayed()
        val options = onAllNodes(isSelectable() and inDialog)
        options.assertCountEquals(3)
        options[0].assertTextEquals("Antigelo").assertIsNotSelected()
        options[1].assertTextEquals("Lavoro").assertIsSelected()
        options[2].assertTextEquals("Nessun profilo").assertIsNotSelected()
    }

    @Test
    fun `should explain that there are no profiles to choose from, with none selected`() = runComposeUiTest {
        // Given
        setContent { AreaDetailContent(uiState = aDetail(profile = following(null, profiles = emptyList()))) }

        // When
        onNodeWithText("Nessun profilo").performClick()

        // Then
        onNode(isSelectable() and inDialog).assertTextEquals("Nessun profilo").assertIsSelected()
        onNodeWithText("Non ci sono profili tra cui scegliere").assertIsDisplayed()
    }

    @Test
    fun `should send the chosen profile at once and close the list`() = runComposeUiTest {
        // Given
        val choices = mutableListOf<String?>()
        setContent { AreaDetailContent(uiState = aDetail(profile = following(work)), onProfileChoose = { choices += it }) }
        onNodeWithText("Lavoro").performClick()

        // When
        onNodeWithText("Antigelo").performClick()

        // Then
        choices shouldBe listOf("frost")
        onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `should ask to confirm that the area follows no profile, and send it only after the confirmation`() = runComposeUiTest {
        // Given
        val choices = mutableListOf<String?>()
        setContent { AreaDetailContent(uiState = aDetail(profile = following(work)), onProfileChoose = { choices += it }) }

        listOf("Annulla" to emptyList(), "Conferma" to listOf<String?>(null)).forEach { (answer, expectedChoices) ->
            withClue(answer) {
                // When
                onNodeWithText("Lavoro").performClick()
                onNodeWithText("Nessun profilo").performClick()

                // Then
                onNodeWithText("Non seguire nessun profilo?").assertIsDisplayed()
                onNodeWithText("L'area non verrà scaldata finché non scegli un altro profilo.").assertIsDisplayed()
                choices shouldBe emptyList()

                // When
                onNodeWithText(answer).performClick()

                // Then
                onNode(isDialog()).assertDoesNotExist()
                onNodeWithText("Lavoro").assertIsDisplayed()
                choices shouldBe expectedChoices
            }
        }
    }

    @Test
    fun `should close the list without a confirmation when the area already follows no profile`() = runComposeUiTest {
        // Given
        setContent { AreaDetailContent(uiState = aDetail(profile = following(null))) }
        onNodeWithText("Nessun profilo").performClick()

        // When
        onNode(hasText("Nessun profilo") and inDialog).performClick()

        // Then
        onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `should send the selected profile, or none, without a confirmation after a choice that failed`() = runComposeUiTest {
        // Given
        val choices = mutableListOf<String?>()
        var uiState by mutableStateOf(aDetail(profile = following(work)))
        setContent { AreaDetailContent(uiState = uiState, onProfileChoose = { choices += it }) }

        listOf(work to "Lavoro", null to "Nessun profilo").forEach { (followed, name) ->
            withClue(name) {
                choices.clear()
                uiState = aDetail(profile = following(followed).copy(changeFailed = true))
                onNodeWithText(name).performClick()

                // When
                onNode(hasText(name) and inDialog).assertIsSelected().performClick()

                // Then
                onNode(isDialog()).assertDoesNotExist()
                choices shouldBe listOf(followed?.id)
            }
        }
    }

    @Test
    fun `should show the wait of a choice, with the profile that the user cannot tap`() = runComposeUiTest {
        // Given
        var uiState by mutableStateOf(aDetail(profile = following(work)))
        setContent { AreaDetailContent(uiState = uiState) }
        onNodeWithText("Cambio in corso…").assertDoesNotExist()
        onNodeWithText("Lavoro").assertIsEnabled()

        // When
        uiState = aDetail(profile = following(work).copy(changing = true))

        // Then
        onNodeWithText("Cambio in corso…").assertIsDisplayed()
        onNodeWithText("Lavoro").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun `should tell that the profile was not changed until the user closes the message`() = runComposeUiTest {
        // Given
        var dismissals = 0
        var uiState by mutableStateOf(aDetail(profile = following(work)))
        setContent { AreaDetailContent(uiState = uiState, onProfileFailureDismiss = { dismissals++ }) }
        onNodeWithText("Profilo non modificato").assertDoesNotExist()

        // When
        uiState = aDetail(profile = following(work).copy(changeFailed = true))

        // Then
        onNodeWithText("Profilo non modificato").assertIsDisplayed()
        onNodeWithText("Lavoro").assertIsEnabled()

        // When
        onNodeWithContentDescription("Chiudi errore di profilo").performClick()

        // Then
        dismissals shouldBe 1
    }

    @Test
    fun `should show the wait and the failure of the profile only, and read it again when the user taps Riprova`() = runComposeUiTest {
        // Given
        var retries = 0
        var uiState by mutableStateOf(aDetail(profile = ProfileUiState.Loading))

        // When
        setContent { AreaDetailContent(uiState = uiState, onProfileRetry = { retries++ }) }

        // Then
        onNodeWithText("Profilo").assertIsDisplayed()
        onNodeWithTag("profile_loading_indicator").assertIsDisplayed()
        onNodeWithText("21.0°").assertIsDisplayed()

        // When
        uiState = aDetail(profile = ProfileUiState.Unavailable)

        // Then
        onNodeWithTag("profile_loading_indicator").assertDoesNotExist()
        onNodeWithText("Profilo non disponibile").assertIsDisplayed()
        onNodeWithText("21.0°").assertIsDisplayed()
        onNodeWithTag("schedule_loading_indicator").assertIsDisplayed()

        // When
        onNodeWithText("Riprova").performClick()

        // Then
        retries shouldBe 1
    }

    @Test
    fun `should show the profile only in an area with a heater, and no schedule in the others`() = runComposeUiTest {
        // Given
        val noSchedule = "Nessun programma di riscaldamento in uso"
        var uiState by mutableStateOf(aDetail(profile = following(work)))
        setContent { AreaDetailContent(uiState = uiState) }

        listOf(
            FieldResult.Success(true) to true,
            FieldResult.Success(false) to true,
            FieldResult.Failure("unknown state") to true,
            FieldResult.Success(null) to false
        ).forEach { (heaterOn, hasHeater) ->
            withClue(heaterOn) {
                // When
                uiState = aDetail(profile = following(work), heaterOn = heaterOn)
                waitForIdle()

                // Then
                onAllNodesWithText("Lavoro").assertCountEquals(if (hasHeater) 1 else 0)
                onAllNodesWithText(noSchedule).assertCountEquals(if (hasHeater) 0 else 1)
            }
        }
    }

    @Test
    fun `should let the user choose a profile with heating off, and still tell that the schedule is not in function`() = runComposeUiTest {
        // Given
        val choices = mutableListOf<String?>()
        val allDay = ScheduleSpan(TimeOfDay(0, 0), TimeOfDay(24, 0), 18.0)
        val schedule = ScheduleUiState.Loaded(
            today = DaySchedule(Weekday.MONDAY, listOf(allDay)),
            inProgress = allDay,
            otherDays = emptyList(),
            nextChange = null,
            now = TimeOfDay(9, 15)
        )

        // When
        setContent {
            AreaDetailContent(
                uiState = aDetail(profile = following(work), heatingActive = false, schedule = schedule),
                onProfileChoose = { choices += it }
            )
        }
        onNodeWithText("Lavoro").performClick()
        onNodeWithText("Antigelo").performClick()

        // Then
        choices shouldBe listOf("frost")
        onNodeWithText("Riscaldamento spento: il programma non è in funzione").assertIsDisplayed()
    }

    @Test
    fun `should read a long list as a choice among its rows, each at least 48 dp high, and scroll it`() = runComposeUiTest {
        // Given
        val many = (1..40).map { HeatingProfile(id = "$it", name = "Profilo numero $it") }
        setContent { AreaDetailContent(uiState = aDetail(profile = following(many.first(), profiles = many))) }

        // When
        onNodeWithText("Profilo numero 1").performClick()

        // Then
        onAllNodes(isSelectable() and inDialog).onFirst()
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))

        // When
        onNodeWithText("Nessun profilo").performScrollTo()

        // Then
        onNodeWithText("Nessun profilo").assertIsDisplayed()
    }

    private val inDialog = hasAnyAncestor(isDialog())
    private val frost = HeatingProfile(id = "frost", name = "Antigelo")
    private val work = HeatingProfile(id = "work", name = "Lavoro")

    private fun following(followed: HeatingProfile?, profiles: List<HeatingProfile> = listOf(frost, work)) =
        ProfileUiState.Loaded(profiles = profiles, followed = followed)

    private fun aDetail(
        profile: ProfileUiState,
        heaterOn: FieldResult<Boolean?> = FieldResult.Success(false),
        heatingActive: Boolean = true,
        schedule: ScheduleUiState = ScheduleUiState.Loading,
    ) = AreaDetailUiState.Success(
        area = anArea(
            name = "Soggiorno",
            measurements = anAreaMeasurements(
                heating = aHeatingMeasurements(targetTemperature = FieldResult.Success(21.0), heaterOn = heaterOn)
            )
        ),
        heatingActive = FieldResult.Success(heatingActive),
        connectionState = ConnectionState.Connected,
        schedule = schedule,
        profile = profile,
        targetUntil = null
    )
}
