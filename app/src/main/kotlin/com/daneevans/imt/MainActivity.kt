package com.daneevans.imt

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.daneevans.imt.meshtastic.MeshtasticCommunicator
import com.daneevans.imt.ui.navigation.AppNavigation
import com.daneevans.imt.ui.theme.IMTTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var meshtasticCommunicator: MeshtasticCommunicator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            IMTTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        meshtasticCommunicator.connect()
    }

    override fun onStop() {
        super.onStop()
        meshtasticCommunicator.disconnect()
    }
}
