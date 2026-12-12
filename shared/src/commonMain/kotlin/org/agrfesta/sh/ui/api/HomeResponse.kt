package org.agrfesta.sh.ui.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed class FieldResult<out T> {
    @Serializable
    @SerialName("success")
    data class Success<out T>(val value: T) : FieldResult<T>()

    @Serializable
    @SerialName("failure")
    data class Failure(val error: String) : FieldResult<Nothing>()
}

@Serializable
data class GlobalState(
    val heatingActive: FieldResult<Boolean>,
    val strategy: FieldResult<String?>,
)

@Serializable
data class HeatingMeasurements(
    val currentTemperature: FieldResult<Double?>,
    // Null when the area has no heater or no temperature setting; a missing key reads the same way.
    val targetTemperature: FieldResult<Double?> = FieldResult.Success(null),
)

@Serializable
data class HumidityMeasurements(
    val relative: FieldResult<Double?>,
)

@Serializable
data class AreaMeasurements(
    val heating: HeatingMeasurements? = null,
    val humidity: HumidityMeasurements? = null,
)

@Serializable
data class Area(
    val id: String,
    val name: String,
    val measurements: AreaMeasurements,
    // Absent in older backend payloads: treated as "no alerts", not as a verified all-clear.
    val activeAlerts: FieldResult<List<String>> = FieldResult.Success(emptyList()),
)

@Serializable
data class HomeResponse(
    val globalState: GlobalState,
    val areas: List<Area>,
)
