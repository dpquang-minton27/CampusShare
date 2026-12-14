package com.example.baocaocuoiky

import android.app.Application
import com.example.baocaocuoiky.data.remote.FirebaseSyncManager
import android.util.Log
import com.google.firebase.FirebaseApp
class CampusShareApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseSyncManager.init(this)
    }
}
