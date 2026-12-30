package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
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
    version = 2,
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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Draft cart item discount columns
                db.execSQL("ALTER TABLE draft_cart_items ADD COLUMN discountType TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE draft_cart_items ADD COLUMN discountValue TEXT NOT NULL DEFAULT '0'")

                // Historical bill item discount columns
                db.execSQL("ALTER TABLE bill_items ADD COLUMN discountType TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE bill_items ADD COLUMN discountValue TEXT NOT NULL DEFAULT '0'")
                db.execSQL("ALTER TABLE bill_items ADD COLUMN discountAmount TEXT NOT NULL DEFAULT '0'")

                // Historical bill-level discount & subtotal columns (backfill subtotal = existing totalAmount)
                db.execSQL("ALTER TABLE bills ADD COLUMN subtotalAmount TEXT NOT NULL DEFAULT '0'")
                db.execSQL("ALTER TABLE bills ADD COLUMN discountType TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE bills ADD COLUMN discountValue TEXT NOT NULL DEFAULT '0'")
                db.execSQL("ALTER TABLE bills ADD COLUMN discountAmount TEXT NOT NULL DEFAULT '0'")
                db.execSQL("UPDATE bills SET subtotalAmount = totalAmount")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(context, AppDatabase::class.java, "cartbill_pos.db")
                .addMigrations(MIGRATION_1_2)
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
