package ru.kitchenflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import ru.kitchenflow.core.designsystem.KitchenFlowTheme
import ru.kitchenflow.navigation.KitchenFlowRoot

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KitchenFlowTheme {
                KitchenFlowRoot()
            }
        }
    }
}
