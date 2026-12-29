package com.earworm.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.earworm.app.ui.EarwormRoot
import com.earworm.app.ui.EarwormTheme

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels {
        viewModelFactory {
            initializer {
                val app = application as EarwormApp
                AppViewModel(app.store, app.sounds)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { EarwormTheme { EarwormRoot(model) } }
    }

    override fun onStop() {
        super.onStop()
        // Rotating the phone should not cut a sound short; leaving the app should.
        if (!isChangingConfigurations) model.jukebox.release()
    }
}
