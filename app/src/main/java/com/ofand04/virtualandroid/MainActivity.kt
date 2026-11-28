package com.ofand04.virtualandroid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.ofand04.virtualandroid.apps.AppsController
import com.ofand04.virtualandroid.ui.AppController
import com.ofand04.virtualandroid.ui.AppRoot
import com.ofand04.virtualandroid.ui.AppTheme

class MainActivity : ComponentActivity() {
    private lateinit var controller: AppController
    private lateinit var apps: AppsController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controller = AppController(this)
        apps = AppsController(this) { level, text -> controller.logEvent(level, text) }
        controller.load()
        setContent {
            AppTheme(fontScale = controller.currentFontScale, uiScale = controller.currentUiScale) {
                AppRoot(controller, apps)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        controller.onResume()
    }

    override fun onPause() {
        controller.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        controller.onDestroy()
        apps.onDestroy()
        super.onDestroy()
    }
}
