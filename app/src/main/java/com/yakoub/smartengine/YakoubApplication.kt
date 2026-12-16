package com.yakoub.smartengine

import android.app.Application
import com.yakoub.smartengine.browser.BrowserEngine
import com.yakoub.smartengine.tasks.TaskRepository

class YakoubApplication : Application() {
    lateinit var browser: BrowserEngine
        private set
    lateinit var tasks: TaskRepository
        private set

    override fun onCreate() {
        super.onCreate()
        browser = BrowserEngine(this)
        tasks = TaskRepository(this)
    }
}
