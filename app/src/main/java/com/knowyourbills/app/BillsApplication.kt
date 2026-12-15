package com.knowyourbills.app

import android.app.Application
import com.knowyourbills.app.data.AppDatabase
import com.knowyourbills.app.data.Repository
import com.knowyourbills.app.work.AutoCutWorker

class BillsApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.build(this) }
    val repository: Repository by lazy { Repository(database) }
    val profile: com.knowyourbills.app.data.ProfileStore by lazy { com.knowyourbills.app.data.ProfileStore(this) }

    override fun onCreate() {
        super.onCreate()
        AutoCutWorker.schedule(this)
    }
}
