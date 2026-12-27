package com.mechatools.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mechatools.app.ui.navigation.MechaNavGraph
import com.mechatools.app.ui.theme.MechaToolsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MechaToolsTheme {
                MechaNavGraph()
            }
        }
    }
}
