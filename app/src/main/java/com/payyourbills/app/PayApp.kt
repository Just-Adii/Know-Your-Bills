package com.payyourbills.app

import android.app.Application
import com.payyourbills.app.data.AppDatabase
import com.payyourbills.app.data.Repository
import com.payyourbills.app.work.AutoCutWorker

class PayApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.build(this) }
    val repository: Repository by lazy { Repository(database) }

    override fun onCreate() {
        super.onCreate()
        AutoCutWorker.schedule(this)
    }
}
