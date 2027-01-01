package com.wristcomic

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.wristcomic.ui.WristComicApp
import com.wristcomic.ui.theme.WristComicTheme

class MainActivity : ComponentActivity() {
    private var resumeLatestToken by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_OPEN,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
            overrideActivityTransition(
                OVERRIDE_TRANSITION_CLOSE,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
        }
        consumeResumeIntent(intent)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            WristComicTheme {
                WristComicApp(resumeLatestToken = resumeLatestToken)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeResumeIntent(intent)
    }

    private fun consumeResumeIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_RESUME_LATEST, false) == true) {
            intent.removeExtra(EXTRA_RESUME_LATEST)
            resumeLatestToken += 1
        }
    }

    companion object {
        const val EXTRA_RESUME_LATEST = "com.wristcomic.extra.RESUME_LATEST"
    }
}