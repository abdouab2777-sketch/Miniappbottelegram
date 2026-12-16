package com.yakoub.smartengine

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.yakoub.smartengine.ui.AppShell
import com.yakoub.smartengine.ui.theme.YakoubTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as YakoubApplication
        setContent { YakoubTheme { AppShell(app.browser, app.tasks) } }
    }

    override fun onDestroy() {
        super.onDestroy()
        // GeckoRuntime is application-scoped; don't close it on activity recreation.
    }
}
