package io.github.mssmrc.macros.ui.treinos

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mssmrc.macros.MacrosApp
import io.github.mssmrc.macros.dados.Aparencia
import io.github.mssmrc.macros.ui.ajustes.SecaoPrivacidade
import io.github.mssmrc.macros.ui.componentes.TelaInterna
import io.github.mssmrc.macros.ui.tema.Tema
import io.github.mssmrc.macros.ui.tema.TemaMacros

/** Aberta pelo Health Connect quando a pessoa pergunta como o app usa os dados. */
class PrivacidadeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        val preferencias = (application as MacrosApp).dependencias.preferencias
        setContent {
            val aparencia by preferencias.aparencia.collectAsStateWithLifecycle(Aparencia())
            TemaMacros(aparencia) {
                Box(Modifier.fillMaxSize().background(Tema.cores.fundo)) { TelaInterna("Como o app usa seus dados", ::finish) { SecaoPrivacidade() } }
            }
        }
    }
}
