package com.example.pontoverde

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.example.pontoverde.data.SyncWorker
import com.example.pontoverde.ui.navigation.PontoVerdeNavHost
import com.example.pontoverde.ui.theme.PontoverdeTheme
import com.google.firebase.auth.FirebaseAuth
import org.osmdroid.config.Configuration

class MainActivity : ComponentActivity() {

    // Avisa quando a app abre com sessão iniciada e quando alguém entra: pede a sincronização do histórico
    private val aoMudarUtilizador = FirebaseAuth.AuthStateListener { auth ->
        if (auth.currentUser != null) SyncWorker.agendar(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseAuth.getInstance().addAuthStateListener(aoMudarUtilizador)

        // Configuração do osmdroid: cache do mapa e identificação da app perante os servidores
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = "PontoVerde/1.0 (projeto académico, Android)"

        enableEdgeToEdge()
        setContent {
            PontoverdeTheme {
                PontoVerdeNavHost(Modifier.fillMaxSize())
            }
        }
    }

    override fun onDestroy() {
        FirebaseAuth.getInstance().removeAuthStateListener(aoMudarUtilizador)
        super.onDestroy()
    }
}
