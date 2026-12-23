package com.zhenxiang.superimage

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.zhenxiang.superimage.home.HomeViewModel
import com.zhenxiang.superimage.ui.SalviaApp

class MainActivity : AppCompatActivity() {

    private val graph get() = (application as SuperImageApplication).graph

    private val viewModel: HomeViewModel by viewModels { HomeViewModel.Factory(graph) }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        graph.inputImageBus.submit(intent)
        setContent { SalviaApp(viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        graph.inputImageBus.submit(intent)
    }
}
