package com.yoshin.app.data.remote

import com.yoshin.app.domain.SymptomLevel
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant
import java.time.LocalDate

/** Request and response bodies, mirroring docs/api-contract.md. Unknown fields are ignored. */

object InstantSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): Instant = Instant.parse(decoder.decodeString())
}

object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

typealias IsoInstant = @Serializable(with = InstantSerializer::class) Instant
typealias IsoDate = @Serializable(with = LocalDateSerializer::class) LocalDate

// ---- auth ----

@Serializable
data class PatientLoginRequest(val phone: String, val pin: String)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class UserDto(
    val id: String,
    val role: String,
    val displayName: String? = null,
    val preferredLanguage: String? = null,
    val patientId: String? = null,
)

@Serializable
data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long? = null,
    val user: UserDto? = null,
)

// ---- sync push ----

@Serializable
data class CheckInDto(
    val id: String,
    val checkedInAt: IsoInstant,
    val pain: Int,
    val breathlessness: SymptomLevel,
    val fatigue: SymptomLevel,
    val heartRate: Int? = null,
    val systolic: Int? = null,
    val diastolic: Int? = null,
    val chestPain: Boolean,
    val notes: String? = null,
)

@Serializable
data class PushRequest(val checkIns: List<CheckInDto> = emptyList())

@Serializable
data class RejectedDto(val id: String, val reason: String)

@Serializable
data class PushResponse(
    val accepted: List<String> = emptyList(),
    val rejected: List<RejectedDto> = emptyList(),
    val serverTime: IsoInstant,
)

// ---- sync pull ----

@Serializable
data class SyncPatientDto(
    val id: String,
    val displayName: String,
    val surgeryType: String? = null,
    val surgeryDate: IsoDate? = null,
    val emergencyPhone: String? = null,
    val timezone: String? = null,
    val assignedClinicianName: String? = null,
    val updatedAt: IsoInstant,
    val deletedAt: IsoInstant? = null,
)

@Serializable
data class SyncCheckInDto(
    val id: String,
    val checkedInAt: IsoInstant,
    val pain: Int,
    val breathlessness: SymptomLevel,
    val fatigue: SymptomLevel,
    val heartRate: Int? = null,
    val systolic: Int? = null,
    val diastolic: Int? = null,
    val chestPain: Boolean,
    val notes: String? = null,
    val updatedAt: IsoInstant,
    val deletedAt: IsoInstant? = null,
)

/** Only the tables this version of the app stores; medications, plans and alerts come later. */
@Serializable
data class ChangesDto(
    val patients: List<SyncPatientDto> = emptyList(),
    val checkIns: List<SyncCheckInDto> = emptyList(),
)

@Serializable
data class PullResponse(val changes: ChangesDto, val serverTime: IsoInstant)
