package com.example

import android.app.Application
import com.example.data.backup.BackupManager
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.CartBillRepository
import com.example.printer.BluetoothPrinterManager

class CartBillApp : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var preferences: PreferencesRepository
        private set
    lateinit var repository: CartBillRepository
        private set
    lateinit var printerManager: BluetoothPrinterManager
        private set
    lateinit var backupManager: BackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        preferences = PreferencesRepository(this)
        repository = CartBillRepository(this, database, preferences)
        printerManager = BluetoothPrinterManager(this)
        backupManager = BackupManager(this, database, preferences)
    }
}
