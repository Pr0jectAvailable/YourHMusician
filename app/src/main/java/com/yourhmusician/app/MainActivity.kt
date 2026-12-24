package com.yourhmusician.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.yourhmusician.app.notifications.ReminderScheduler
import com.yourhmusician.app.ui.StudioViewModel
import com.yourhmusician.app.ui.YourHMusicianApp
import com.yourhmusician.app.ui.theme.YourHMusicianTheme

class MainActivity : ComponentActivity() {
    private val viewModel: StudioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderScheduler.ensureChannel(applicationContext)
        if (viewModel.settings.remindersEnabled) ReminderScheduler.scheduleNext(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            YourHMusicianTheme {
                YourHMusicianApp(viewModel)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // No microphone capture or playback should continue while the UI is not visible.
        viewModel.onAppBackgrounded()
    }
}
