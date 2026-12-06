package com.vibechrome.app.ui.screens

import android.content.Context
import android.webkit.WebView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.vibechrome.app.data.prefs.AvailableLanguages
import com.vibechrome.app.data.prefs.ThemeMode
import com.vibechrome.app.data.repo.ClearPeriod
import com.vibechrome.app.ui.MainViewModel
import com.vibechrome.app.ui.settings.SettingsViewModel

private enum class SettingsSection {
    ROOT, SEARCH, HOMEPAGE, LANGUAGE, PRIVACY, SITE, APPEARANCE, DOWNLOADS, ABOUT
}

object BuildInfo {
    const val VERSION_NAME = "1.2.6"
    const val VERSION_CODE = 3
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsVm: SettingsViewModel,
    mainVm: MainViewModel,
    onClose: () -> Unit
) {
    val settings by settingsVm.settings.collectAsState()
    var section by remember { mutableStateOf(SettingsSection.ROOT) }

    var clearDialog by remember { mutableStateOf(false) }
    var addEngineDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (section) {
                            SettingsSection.ROOT -> "Paramètres"
                            SettingsSection.SEARCH -> "Moteur de recherche"
                            SettingsSection.HOMEPAGE -> "Page d'accueil"
                            SettingsSection.LANGUAGE -> "Langue"
                            SettingsSection.PRIVACY -> "Confidentialité et sécurité"
                            SettingsSection.SITE -> "Paramètres du site"
                            SettingsSection.APPEARANCE -> "Accessibilité et apparence"
                            SettingsSection.DOWNLOADS -> "Téléchargements"
                            SettingsSection.ABOUT -> "À propos de VibeChrome"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (section == SettingsSection.ROOT) onClose() else section = SettingsSection.ROOT
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        }
    ) { padding ->
        when (section) {
            SettingsSection.ROOT -> LazyColumn(modifier = Modifier.padding(padding)) {
                item { SettingsEntry("Moteur de recherche", settings.searchEngine().name) { section = SettingsSection.SEARCH } }
                item { SettingsEntry("Page d'accueil", settings.homepageUrl) { section = SettingsSection.HOMEPAGE } }
                item { SettingsEntry("Langue", AvailableLanguages.forCode(settings.language).label) { section = SettingsSection.LANGUAGE } }
                item { SettingsEntry("Confidentialité et sécurité", "Effacer les données, blocage des traqueurs") { section = SettingsSection.PRIVACY } }
                item { SettingsEntry("Paramètres du site", "JavaScript, cookies, autorisations") { section = SettingsSection.SITE } }
                item { SettingsEntry("Accessibilité et apparence", "Thème, zoom du texte, position de la barre") { section = SettingsSection.APPEARANCE } }
                item { SettingsEntry("Téléchargements", "Emplacement d'enregistrement") { section = SettingsSection.DOWNLOADS } }
                item { SettingsEntry("À propos de VibeChrome", "Version et informations") { section = SettingsSection.ABOUT } }
            }

            SettingsSection.SEARCH -> Column(modifier = Modifier.padding(padding).verticalScroll(rememberScrollState())) {
                settings.allEngines().forEach { engine ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { settingsVm.setSearchEngine(engine.id) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = settings.searchEngineId == engine.id, onClick = {
                            settingsVm.setSearchEngine(engine.id)
                        })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(engine.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                engine.template,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (engine.custom) {
                            TextButton(onClick = { settingsVm.removeCustomEngine(engine.id) }) { Text("Retirer") }
                        }
                    }
                }
                Button(
                    onClick = { addEngineDialog = true },
                    modifier = Modifier.padding(16.dp)
                ) { Text("Ajouter un moteur de recherche personnalisé") }
            }

            SettingsSection.HOMEPAGE -> HomepageSection(settingsVm = settingsVm, settings = settings)

            SettingsSection.LANGUAGE -> Column(modifier = Modifier.padding(padding)) {
                Text(
                    "Préférence de langue (utilisée pour les requêtes web)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
                AvailableLanguages.all.forEach { lang ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { settingsVm.setLanguage(lang.code) }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = settings.language == lang.code, onClick = { settingsVm.setLanguage(lang.code) })
                        Text(lang.label)
                    }
                }
            }

            SettingsSection.PRIVACY -> Column(modifier = Modifier.padding(padding)) {
                SettingsSwitch("Blocage des traqueurs et publicités", settings.trackerBlocking) { settingsVm.setTrackerBlocking(it) }
                SettingsSwitch("Toujours utiliser une connexion sécurisée (HTTPS)", settings.httpsOnly) { settingsVm.setHttpsOnly(it) }
                SettingsSwitch("Ne pas me suivre (Do Not Track)", settings.doNotTrack) { settingsVm.setDoNotTrack(it) }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Button(
                    onClick = { clearDialog = true },
                    modifier = Modifier.padding(16.dp)
                ) { Text("Effacer les données de navigation") }
            }

            SettingsSection.SITE -> Column(modifier = Modifier.padding(padding)) {
                SettingsSwitch("JavaScript", settings.javascriptEnabled) { settingsVm.setJavascript(it) }
                SettingsSwitch("Cookies", settings.cookiesEnabled) { settingsVm.setCookies(it) }
                SettingsSwitch("Fenêtres surgissantes (pop-ups)", settings.popupsAllowed) { settingsVm.setPopupsAllowed(it) }
                SettingsSwitch("Localisation", settings.locationAllowed) { settingsVm.setLocationAllowed(it) }
                SettingsSwitch("Caméra", settings.cameraAllowed) { settingsVm.setCameraAllowed(it) }
                SettingsSwitch("Microphone", settings.micAllowed) { settingsVm.setMicAllowed(it) }
                SettingsSwitch("Mode ordinateur par défaut", settings.desktopByDefault) { settingsVm.setDesktopByDefault(it) }
            }

            SettingsSection.APPEARANCE -> Column(modifier = Modifier.padding(padding).verticalScroll(rememberScrollState())) {
                Text("Thème", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(16.dp))
                listOf(
                    ThemeMode.SYSTEM to "Système",
                    ThemeMode.LIGHT to "Clair",
                    ThemeMode.DARK to "Sombre"
                ).forEach { (mode, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { settingsVm.setTheme(mode) }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = settings.themeMode == mode, onClick = { settingsVm.setTheme(mode) })
                        Text(label)
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text("Zoom du texte : ${settings.textZoomPercent}%", modifier = Modifier.padding(horizontal = 16.dp))
                Slider(
                    value = settings.textZoomPercent.toFloat(),
                    onValueChange = { settingsVm.setTextZoom(it.toInt()) },
                    valueRange = 50f..200f,
                    steps = 14,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text("Position de la barre d'adresse", modifier = Modifier.padding(horizontal = 16.dp))
                Row(modifier = Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = settings.addressBarTop, onClick = { settingsVm.setAddressBarTop(true) })
                    Text("Haut")
                    Spacer(Modifier.width(24.dp))
                    RadioButton(selected = !settings.addressBarTop, onClick = { settingsVm.setAddressBarTop(false) })
                    Text("Bas")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SettingsSwitch("Forcer le mode sombre sur les pages web", settings.forceDark) { settingsVm.setForceDark(it) }
            }

            SettingsSection.DOWNLOADS -> Column(modifier = Modifier.padding(padding)) {
                Text(
                    "Emplacement : dossier Téléchargements du système",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
                SettingsSwitch("Demander où enregistrer chaque fichier", settings.askDownloadLocation) {
                    settingsVm.setAskDownloadLocation(it)
                }
            }

            SettingsSection.ABOUT -> AboutSection()
        }
    }

    if (clearDialog) {
        ClearBrowsingDialog(
            onConfirm = { history, cookies, cache, since ->
                mainVm.clearBrowsingData(history, cookies, cache, since)
                clearDialog = false
            },
            onDismiss = { clearDialog = false }
        )
    }

    if (addEngineDialog) {
        AddEngineDialog(
            onConfirm = { name, template ->
                settingsVm.addCustomEngine(name, template)
                addEngineDialog = false
            },
            onDismiss = { addEngineDialog = false }
        )
    }
}

@Composable
private fun HomepageSection(settingsVm: SettingsViewModel, settings: com.vibechrome.app.data.prefs.BrowserSettings) {
    var url by remember(settings.homepageUrl) { mutableStateOf(settings.homepageUrl) }

    Column(modifier = Modifier.padding(16.dp)) {
        SettingsSwitch("Afficher le bouton d'accueil", settings.homeButtonEnabled) {
            settingsVm.setHomeButtonEnabled(it)
        }
        Spacer(Modifier.height(16.dp))
        Text("URL de la page d'accueil", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("https://exemple.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row {
            Button(
                onClick = { settingsVm.setHomepageUrl(url) },
                enabled = url.isNotBlank()
            ) { Text("Enregistrer") }
            TextButton(onClick = {
                settingsVm.setHomepageUrl("https://duckduckgo.com")
            }) { Text("Réinitialiser") }
        }
    }
}

@Composable
private fun AboutSection() {
    val context = LocalContext.current
    val app = context.applicationContext as com.vibechrome.app.VibeChromeApp
    var clicks by remember { mutableIntStateOf(0) }
    var devDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.padding(16.dp)) {
        Text(
            text = "VibeChrome ${BuildInfo.VERSION_NAME} (${BuildInfo.VERSION_CODE})",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.clickable {
                clicks += 1
                if (clicks >= 5) {
                    devDialog = true
                    clicks = 0
                }
            }
        )
        Text(
            "Navigateur Android natif avec moteur d'extensions hybride Chrome + Firefox.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }

    if (devDialog) {
        DiagnosticsPanel(
            app = app,
            context = context,
            onClose = { devDialog = false }
        )
    }
}

@Composable
private fun DiagnosticsPanel(
    app: com.vibechrome.app.VibeChromeApp,
    context: android.content.Context,
    onClose: () -> Unit
) {
    val logEntries by com.vibechrome.app.browser.DiagnosticsLog.entries.collectAsState()

    fun deviceInfo(): String = buildString {
        appendLine("VibeChrome ${BuildInfo.VERSION_NAME} (${BuildInfo.VERSION_CODE})")
        appendLine("Appareil : ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        appendLine("Android : ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})")
        appendLine("WebView : ${WebView.getCurrentWebViewPackage()?.versionName ?: "inconnue"}")
        val activityManager = context.getSystemService(android.app.Activity::class.java) as? android.app.ActivityManager
        if (activityManager != null) {
            val memoryInfo = android.app.ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memoryInfo)
            appendLine("Mémoire libre : ${memoryInfo.availMem / (1024 * 1024)} Mo / ${memoryInfo.totalMem / (1024 * 1024)} Mo")
        }
        appendLine("Onglets ouverts : ${app.tabManager.tabs.size}")
        appendLine("Extensions installées : ${app.extensionEngine.extensions.value.size}")
        appendLine("Extensions actives : ${app.extensionEngine.activeExtensions().size}")
        appendLine("Package : ${context.packageName}")
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Diagnostic") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                deviceInfo().lineSequence().forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(12.dp))
                Text("Journal récent (${logEntries.size})", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                if (logEntries.isEmpty()) {
                    Text("Aucun événement enregistré.", style = MaterialTheme.typography.bodySmall)
                } else {
                    logEntries.take(50).forEach { entry ->
                        Text(
                            "[${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(entry.timestamp))}] ${entry.kind} - ${entry.message}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    val logText = deviceInfo() + "\n\n" + com.vibechrome.app.browser.DiagnosticsLog.dump()
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("VibeChrome diagnostic", logText))
                }) { Text("Copier") }
                TextButton(onClick = { com.vibechrome.app.browser.DiagnosticsLog.clear() }) { Text("Effacer le journal") }
                TextButton(onClick = onClose) { Text("Fermer") }
            }
        }
    )
}

@Composable
private fun SettingsEntry(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsSwitch(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ClearBrowsingDialog(
    onConfirm: (history: Boolean, cookies: Boolean, cache: Boolean, since: Long) -> Unit,
    onDismiss: () -> Unit
) {
    var period by remember { mutableStateOf(ClearPeriod.LAST_HOUR) }
    var history by remember { mutableStateOf(true) }
    var cookies by remember { mutableStateOf(true) }
    var cache by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Effacer les données de navigation") },
        text = {
            Column {
                Text("Période", style = MaterialTheme.typography.labelLarge)
                ClearPeriod.entries.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = period == p, onClick = { period = p })
                        Text(p.label)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = history, onCheckedChange = { history = it })
                    Text("Historique")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = cookies, onCheckedChange = { cookies = it })
                    Text("Cookies et données de site")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = cache, onCheckedChange = { cache = it })
                    Text("Images et fichiers en cache")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(history, cookies, cache, if (period == ClearPeriod.ALL_TIME) 0L else period.durationMs ?: 0L)
            }) {
                Text("Effacer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
private fun AddEngineDialog(
    onConfirm: (name: String, template: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var template by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouveau moteur de recherche") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom") },
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = template,
                    onValueChange = { template = it },
                    label = { Text("URL avec %s (ex. https://exemple.com/search?q=%s)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank() && template.contains("%s")) onConfirm(name, template) },
                enabled = name.isNotBlank() && template.contains("%s")
            ) { Text("Ajouter") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
