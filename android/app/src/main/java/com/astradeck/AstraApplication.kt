package com.astradeck

import android.app.Application
import com.astradeck.data.AppGraph

class AstraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.get(this)
    }
}
