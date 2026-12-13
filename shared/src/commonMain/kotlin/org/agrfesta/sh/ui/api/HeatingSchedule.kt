package org.agrfesta.sh.ui.api

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable
enum class Weekday { MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY }

/** Minutes from the start of the day: 1440 is the midnight that ends it. */
@Serializable(with = TimeOfDaySerializer::class)
data class TimeOfDay(val minutes: Int) : Comparable<TimeOfDay> {
    constructor(hour: Int, minute: Int) : this(hour * 60 + minute)

    override fun compareTo(other: TimeOfDay) = minutes.compareTo(other.minutes)
}

/** An interval belongs to the [days] it starts on: when it ends before it starts, it continues into the morning after. */
@Serializable
data class HeatingInterval(
    val temperature: Double,
    val startTime: TimeOfDay,
    val endTime: TimeOfDay,
    val days: List<Weekday>,
)

/** [defaultTemperature] holds whenever no interval is active. The intervals never overlap. */
@Serializable
data class HeatingSchedule(
    val defaultTemperature: Double,
    val intervals: List<HeatingInterval>,
)

/** The backend writes a time as `HH:mm`. */
private object TimeOfDaySerializer : KSerializer<TimeOfDay> {
    override val descriptor = PrimitiveSerialDescriptor("TimeOfDay", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): TimeOfDay {
        val (hour, minute) = decoder.decodeString().split(":")
        return TimeOfDay(hour.toInt(), minute.toInt())
    }

    override fun serialize(encoder: Encoder, value: TimeOfDay): Unit =
        throw UnsupportedOperationException("The app only reads the heating schedule")
}
