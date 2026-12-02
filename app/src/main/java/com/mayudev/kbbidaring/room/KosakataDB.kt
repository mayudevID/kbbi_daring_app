package com.mayudev.kbbidaring.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [Kosakata::class],
    version = 1
)

@TypeConverters(Converters::class)

abstract class KosakataDB : RoomDatabase(){
    abstract fun kosakataDB() : KosakataDao
}
