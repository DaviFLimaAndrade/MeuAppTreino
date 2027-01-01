package com.davi.meutreino

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private lateinit var store: Store

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = Store.get(applicationContext)
        setContent {
            AppTheme {
                App(store)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        store.checkNewDay()
        Lembretes.agendar(applicationContext, store.data)
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme(primary = Color(0xFFFF8A50))
        else -> lightColorScheme(primary = Color(0xFFD84315))
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

enum class Aba(val titulo: String) { HOJE("Hoje"), TREINO("Treino"), CORPO("Corpo"), DIETA("Dieta") }

@Composable
fun App(store: Store) {
    var aba by rememberSaveable { mutableStateOf(Aba.HOJE) }
    BackHandler(enabled = aba != Aba.HOJE) { aba = Aba.HOJE }
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                Surface {
                    TabRow(selectedTabIndex = aba.ordinal, modifier = Modifier.statusBarsPadding()) {
                        Aba.entries.forEach { a ->
                            // Conteúdo próprio: o texto padrão da Tab tem margem demais
                            Tab(selected = aba == a, onClick = { aba = a }) {
                                Text(
                                    a.titulo,
                                    modifier = Modifier.padding(vertical = 14.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            when (aba) {
                Aba.HOJE -> HojeScreen(store, padding) { aba = it }
                Aba.TREINO -> TreinoScreen(store, padding)
                Aba.CORPO -> CorpoScreen(store, padding)
                Aba.DIETA -> DietaScreen(store, padding)
            }
        }
        FestaCamada(store)
    }
}
