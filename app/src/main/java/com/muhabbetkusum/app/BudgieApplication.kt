package com.muhabbetkusum.app

import android.app.Application
import com.muhabbetkusum.app.data.BudgieRepository
import com.muhabbetkusum.app.worker.BudgieCareWorker

class BudgieApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        BudgieRepository.getInstance(this)
        BudgieCareWorker.ensureChannel(this)
        BudgieCareWorker.schedule(this)
    }
}
