package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.RigPulseApp
import com.example.ui.viewmodel.RigPulseViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: RigPulseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RigPulseApp(viewModel = viewModel)
        }
    }
}
