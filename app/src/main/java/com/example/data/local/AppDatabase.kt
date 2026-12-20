package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        CategoryEntity::class,
        ProductEntity::class,
        ProductVariationEntity::class,
        BillEntity::class,
        BillItemEntity::class,
        DraftCartItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun productDao(): ProductDao
    abstract fun billDao(): BillDao
    abstract fun draftCartDao(): DraftCartDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(context, AppDatabase::class.java, "cartbill_pos.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Seed only the two editable empty categories requested — NO hardcoded menu products or prices
                        CoroutineScope(Dispatchers.IO).launch {
                            val instance = getInstance(context)
                            instance.categoryDao().insertAll(
                                listOf(
                                    CategoryEntity(name = "Mini Pancakes", sortOrder = 0, iconKey = "pancakes"),
                                    CategoryEntity(name = "French Fries", sortOrder = 1, iconKey = "fries")
                                )
                            )
                        }
                    }
                })
                .build()
        }
    }
}
