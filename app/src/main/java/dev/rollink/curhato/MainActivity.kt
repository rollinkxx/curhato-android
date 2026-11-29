package dev.rollink.curhato

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.rollink.curhato.ui.CurhatoApp
import dev.rollink.curhato.ui.CurhatoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CurhatoTheme {
                val vm: CurhatoViewModel = viewModel()
                CurhatoApp(vm)
            }
        }
    }
}
