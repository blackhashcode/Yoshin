package com.yoshin.app.data.local

import androidx.room.TypeConverter
import com.yoshin.app.domain.SymptomLevel
import com.yoshin.app.domain.SyncStatus
import java.time.Instant
import java.time.LocalDate

class Converters {
    @TypeConverter fun instantToLong(value: Instant?): Long? = value?.toEpochMilli()
    @TypeConverter fun longToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)
    @TypeConverter fun dateToString(value: LocalDate?): String? = value?.toString()
    @TypeConverter fun stringToDate(value: String?): LocalDate? = value?.let(LocalDate::parse)
    @TypeConverter fun symptomToString(value: SymptomLevel): String = value.name
    @TypeConverter fun stringToSymptom(value: String): SymptomLevel = SymptomLevel.valueOf(value)
    @TypeConverter fun statusToString(value: SyncStatus): String = value.name
    @TypeConverter fun stringToStatus(value: String): SyncStatus = SyncStatus.valueOf(value)
}
