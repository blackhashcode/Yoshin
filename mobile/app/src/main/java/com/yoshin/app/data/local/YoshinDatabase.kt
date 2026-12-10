package com.yoshin.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [CheckInEntity::class, PatientEntity::class], version = 1, exportSchema = true)
@TypeConverters(Converters::class)
abstract class YoshinDatabase : RoomDatabase() {
    abstract fun checkInDao(): CheckInDao
    abstract fun patientDao(): PatientDao
}
