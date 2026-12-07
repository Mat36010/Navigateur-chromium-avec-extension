package com.vibechrome.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.vibechrome.desktop.data.DesktopDownloadManager
import com.vibechrome.desktop.data.FileStorage
import com.vibechrome.desktop.ui.AppRoot
import dev.datlag.kcef.KCEF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File

fun main() = application {
    val home = File(System.getProperty("user.home"))
    val storage = FileStorage(File(home, ".vibechrome-desktop"))
    val downloadsDir = File(home, "Downloads/VibeChrome")
    val manager = DesktopDownloadManager(downloadsDir, storage)
    manager.restore()

    Window(
        onCloseRequest = {
            KCEF.disposeBlocking()
            exitApplication()
        },
        title = "VibeChrome Desktop"
    ) {
        var initialized by remember { mutableStateOf(false) }
        var downloading by remember { mutableStateOf(0f) }
        var restartRequired by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            withContext(Dispatchers.IO) {
                KCEF.init(
                    builder = {
                        installDir(File(home, ".vibechrome-desktop/kcef-bundle"))
                        progress {
                            onDownloading { downloading = maxOf(it, 0f) }
                            onInitialized { initialized = true }
                        }
                        settings {
                            cachePath = File(home, ".vibechrome-desktop/cef-cache").absolutePath
                        }
                    },
                    onError = { it?.printStackTrace() },
                    onRestartRequired = { restartRequired = true }
                )
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                KCEF.disposeBlocking()
            }
        }

        if (restartRequired) {
            Text("Red\u00e9marrage requis pour terminer l'installation du moteur.", Modifier.fillMaxSize())
        } else {
            AppRoot(
                downloads = manager,
                engineReady = initialized,
                engineProgress = downloading,
                onOpenFolder = {
                    runCatching { Desktop.getDesktop().open(downloadsDir) }
                },
                onOpenFile = { path ->
                    runCatching { Desktop.getDesktop().open(File(path)) }
                }
            )
        }
    }
}
