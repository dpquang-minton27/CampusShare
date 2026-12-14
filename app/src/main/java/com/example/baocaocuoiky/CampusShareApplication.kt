package com.example.baocaocuoiky

import android.app.Application
import com.example.baocaocuoiky.data.local.AppDataStore
import com.example.baocaocuoiky.data.local.LocalMediaStore

class CampusShareApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        LocalMediaStore.initialize(this)
        AppDataStore.initialize(this)
    }
}
