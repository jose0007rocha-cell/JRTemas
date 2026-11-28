package com.jrocha.hexthemes

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.jrocha.hexthemes.theme.GalaxyThemesLauncher
import com.jrocha.hexthemes.theme.LaunchResult
import com.jrocha.hexthemes.ui.*

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                var tab by remember { mutableIntStateOf(0) }
                val snack = remember { SnackbarHostState() }

                // Eventos do ViewModel: mensagens, abrir Galaxy Themes e compartilhar
                LaunchedEffect(Unit) {
                    vm.events.collect { e ->
                        when (e) {
                            is UiEvent.Message -> snack.showSnackbar(e.text)
                            is UiEvent.Share -> GalaxyThemesLauncher.share(this@MainActivity, e.file)
                            is UiEvent.Launch -> when (val r = GalaxyThemesLauncher.open(this@MainActivity, e.file)) {
                                LaunchResult.Launched -> {}
                                LaunchResult.NotInstalled -> snack.showSnackbar(
                                    "Galaxy Themes não está instalado. Este app só funciona em Galaxy com OneUI oficial."
                                )
                                is LaunchResult.Failed -> snack.showSnackbar(r.reason)
                            }
                        }
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snack) },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.Edit, null) }, label = { Text("Editor") })
                            NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.Menu, null) }, label = { Text("Temas") })
                            NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Default.Settings, null) }, label = { Text("Ativo") })
                            NavigationBarItem(tab == 3, { tab = 3 }, { Icon(Icons.Default.Star, null) }, label = { Text("Plugins") })
                        }
                    }
                ) { pad ->
                    androidx.compose.foundation.layout.Box(Modifier.padding(pad)) {
                        when (tab) {
                            0 -> EditorScreen(vm)
                            1 -> ThemesScreen(vm) { tab = 0 }
                            2 -> KeepAliveScreen(vm)
                            else -> PluginsScreen(vm) { tab = 0 }
                        }
                    }
                }
            }
        }
    }
}
