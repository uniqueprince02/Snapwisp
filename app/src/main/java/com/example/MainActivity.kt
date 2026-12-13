package com.example

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.local.PreferencesRepository
import com.example.service.ScreenshotMonitorService
import com.example.ui.navigation.SnapwispRoot
import com.example.util.LocaleHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    private var screenCaptureCallback: Any? = null

    override fun attachBaseContext(newBase: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val tag = runCatching {
                runBlocking {
                    // Fallback reading stored locale synchronously only on API < 33
                    newBase.getSharedPreferences("snapwisp_locale_compat", Context.MODE_PRIVATE)
                        .getString("lang", "en") ?: "en"
                }
            }.getOrDefault("en")
            super.attachBaseContext(LocaleHelper.wrapContext(newBase, tag))
        } else {
            super.attachBaseContext(newBase)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SnapwispRoot()
        }
    }

    override fun onStart() {
        super.onStart()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val callback = Activity.ScreenCaptureCallback {
                ScreenshotMonitorService.notifyScreenCaptureCallback(this)
            }
            screenCaptureCallback = callback
            runCatching {
                registerScreenCaptureCallback(mainExecutor, callback)
            }
        }
    }

    override fun onStop() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val callback = screenCaptureCallback as? Activity.ScreenCaptureCallback
            if (callback != null) {
                runCatching { unregisterScreenCaptureCallback(callback) }
            }
            screenCaptureCallback = null
        }
        super.onStop()
    }
}
