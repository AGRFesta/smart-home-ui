package org.agrfesta.sh.ui.api

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable
sealed class FieldResult<out T> {
    @Serializable
    @SerialName("success")
    data class Success<out T>(val value: T) : FieldResult<T>()

    @Serializable
    @SerialName("failure")
    data class Failure(val error: String) : FieldResult<Nothing>()
}

// The serialization plugin drops the `?` of a type argument: without an explicit serializer,
// a `FieldResult<Double?>` is read as a `FieldResult<Double>` and fails on a null value.
private open class NullableFieldSerializer<T : Any>(valueSerializer: KSerializer<T>) : KSerializer<FieldResult<T?>> {
    private val delegate = FieldResult.serializer(valueSerializer.nullable)
    override val descriptor: SerialDescriptor = delegate.descriptor

    // Json resolves the "type" discriminator only when the sealed serializer goes through the decoder.
    override fun deserialize(decoder: Decoder): FieldResult<T?> = decoder.decodeSerializableValue(delegate)

    override fun serialize(encoder: Encoder, value: FieldResult<T?>) =
        encoder.encodeSerializableValue(delegate, value)
}

private object NullableDoubleFieldSerializer : NullableFieldSerializer<Double>(Double.serializer())

private object NullableBooleanFieldSerializer : NullableFieldSerializer<Boolean>(Boolean.serializer())

private object NullableStringFieldSerializer : NullableFieldSerializer<String>(String.serializer())

@Serializable
data class GlobalState(
    val heatingActive: FieldResult<Boolean>,
    @Serializable(with = NullableStringFieldSerializer::class)
    val strategy: FieldResult<String?>,
)

@Serializable
data class HeatingMeasurements(
    @Serializable(with = NullableDoubleFieldSerializer::class)
    val currentTemperature: FieldResult<Double?>,
    // Null when the area has no heater or no temperature setting; a missing key reads the same way.
    @Serializable(with = NullableDoubleFieldSerializer::class)
    val targetTemperature: FieldResult<Double?> = FieldResult.Success(null),
    // Null when the area has no heater; a missing key, from a backend older than v1.6, reads the same way.
    @Serializable(with = NullableBooleanFieldSerializer::class)
    val heaterOn: FieldResult<Boolean?> = FieldResult.Success(null),
)

@Serializable
data class HumidityMeasurements(
    @Serializable(with = NullableDoubleFieldSerializer::class)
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
