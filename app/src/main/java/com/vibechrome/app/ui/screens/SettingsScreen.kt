package com.vibechrome.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibechrome.app.data.prefs.AvailableLanguages
import com.vibechrome.app.data.prefs.BrowserSettings
import com.vibechrome.app.data.prefs.ThemeMode
import com.vibechrome.app.data.repo.ClearPeriod
import com.vibechrome.app.diagnostics.DiagnosticLogger
import com.vibechrome.app.ui.MainViewModel
import com.vibechrome.app.ui.Screen
import com.vibechrome.app.ui.settings.SettingsViewModel
import com.vibechrome.app.update.UpdateChecker
import com.vibechrome.app.update.UpdateInfo
import kotlinx.coroutines.launch

private enum class SettingsSection {
    ROOT, SEARCH, ADDRESS_BAR, PRIVACY, SECURITY_CHECK, DEFAULT_BROWSER,
    TABS, HOMEPAGE, APPEARANCE, NOTIFICATIONS, LANGUAGE, SITE,
    ACCESSIBILITY, DOWNLOADS, ABOUT, JS_OPTIM
}

object BuildInfo {
    val VERSION_NAME = com.vibechrome.app.BuildConfig.VERSION_NAME
    val VERSION_CODE = com.vibechrome.app.BuildConfig.VERSION_CODE
}

private data class SettingsItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val destination: SettingsSection
)

private val BASE_ITEMS = listOf(
    SettingsItem("search", "Moteur de recherche", "", SettingsSection.SEARCH),
    SettingsItem("addressbar", "Barre d'adresse", "", SettingsSection.ADDRESS_BAR),
    SettingsItem("privacy", "Confidentialité et sécurité", "", SettingsSection.PRIVACY),
    SettingsItem("checkup", "Contrôle de sécurité", "", SettingsSection.SECURITY_CHECK),
    SettingsItem("default", "Navigateur par défaut", "", SettingsSection.DEFAULT_BROWSER)
)

private val ADVANCED_ITEMS = listOf(
    SettingsItem("tabs", "Onglets", "", SettingsSection.TABS),
    SettingsItem("homepage", "Page d'accueil", "", SettingsSection.HOMEPAGE),
    SettingsItem("appearance", "Apparence", "", SettingsSection.APPEARANCE),
    SettingsItem("notifications", "Notifications", "", SettingsSection.NOTIFICATIONS),
    SettingsItem("language", "Langues", "", SettingsSection.LANGUAGE),
    SettingsItem("site", "Paramètres du site", "", SettingsSection.SITE),
    SettingsItem("accessibility", "Accessibilité", "", SettingsSection.ACCESSIBILITY),
    SettingsItem("downloads", "Téléchargements", "", SettingsSection.DOWNLOADS),
    SettingsItem("about", "À propos de VibeChrome", "", SettingsSection.ABOUT)
)

private fun sectionTitle(section: SettingsSection): String = when (section) {
    SettingsSection.ROOT -> "Paramètres"
    SettingsSection.SEARCH -> "Moteur de recherche"
    SettingsSection.ADDRESS_BAR -> "Barre d'adresse"
    SettingsSection.PRIVACY -> "Confidentialité et sécurité"
    SettingsSection.SECURITY_CHECK -> "Contrôle de sécurité"
    SettingsSection.DEFAULT_BROWSER -> "Navigateur par défaut"
    SettingsSection.TABS -> "Onglets"
    SettingsSection.HOMEPAGE -> "Page d'accueil"
    SettingsSection.APPEARANCE -> "Apparence"
    SettingsSection.NOTIFICATIONS -> "Notifications"
    SettingsSection.LANGUAGE -> "Langues"
    SettingsSection.SITE -> "Paramètres du site"
    SettingsSection.ACCESSIBILITY -> "Accessibilité"
    SettingsSection.DOWNLOADS -> "Téléchargements"
    SettingsSection.ABOUT -> "À propos de VibeChrome"
    SettingsSection.JS_OPTIM -> "Optimisation et sécurité JavaScript"
}

private fun entrySubtitle(section: SettingsSection, settings: BrowserSettings): String = when (section) {
    SettingsSection.SEARCH -> settings.searchEngine().name
    SettingsSection.ADDRESS_BAR -> if (settings.addressBarTop) "En haut" else "En bas"
    SettingsSection.PRIVACY -> "Effacer les données, cookies, navigation sécurisée"
    SettingsSection.SECURITY_CHECK -> securityCheckSubtitle(settings)
    SettingsSection.DEFAULT_BROWSER -> "Ouvrir les réglages système"
    SettingsSection.TABS -> autoCloseLabel(settings.autoCloseTabs)
    SettingsSection.HOMEPAGE -> settings.homepageUrl.ifBlank { "Page d'accueil VibeChrome" }
    SettingsSection.APPEARANCE -> themeLabel(settings.themeMode)
    SettingsSection.NOTIFICATIONS -> if (settings.downloadNotifications) "Téléchargements activés" else "Désactivées"
    SettingsSection.LANGUAGE -> AvailableLanguages.forCode(settings.language).label
    SettingsSection.SITE -> "JavaScript, cookies, autorisations"
    SettingsSection.ACCESSIBILITY -> "Zoom ${settings.textZoomPercent}%"
    SettingsSection.DOWNLOADS -> "Emplacement d'enregistrement"
    SettingsSection.ABOUT -> "Version et informations"
    else -> ""
}

private fun themeLabel(mode: ThemeMode) = when (mode) {
    ThemeMode.SYSTEM -> "Paramètre système par défaut"
    ThemeMode.LIGHT -> "Clair"
    ThemeMode.DARK -> "Sombre"
}

private fun autoCloseLabel(value: String) = when (value) {
    "day" -> "Fermer après 1 jour d'inactivité"
    "week" -> "Fermer après 1 semaine d'inactivité"
    else -> "Jamais"
}

private fun securityCheckSubtitle(settings: BrowserSettings): String {
    if (settings.securityCheckTime == 0L) return "Jamais vérifié"
    val ageH = (System.currentTimeMillis() - settings.securityCheckTime) / 3_600_000L
    return "Vérifié il y a $ageH h"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsVm: SettingsViewModel,
    mainVm: MainViewModel,
    onClose: () -> Unit
) {
    val settings by settingsVm.settings.collectAsState()
    val context = LocalContext.current
    var developerMode by remember { mutableStateOf(DiagnosticLogger.isDeveloperMode(context)) }
    var section by remember { mutableStateOf(SettingsSection.ROOT) }
    var query by remember { mutableStateOf(TextFieldValue("")) }

    var clearDialog by remember { mutableStateOf(false) }
    var addEngineDialog by remember { mutableStateOf(false) }

    val back: () -> Unit = {
        if (section == SettingsSection.ROOT) onClose() else section = SettingsSection.ROOT
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(sectionTitle(section)) },
                navigationIcon = {
                    IconButton(onClick = back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        }
    ) { padding ->
        when (section) {
            SettingsSection.ROOT -> RootSection(
                settings = settings,
                query = query,
                onQueryChange = { query = it },
                developerMode = developerMode,
                onSelect = { section = it },
                onOpenDiagnostic = { mainVm.open(Screen.DIAGNOSTIC) },
                modifier = Modifier.padding(padding)
            )
            SettingsSection.SEARCH -> SearchSection(
                settings = settings,
                settingsVm = settingsVm,
                onAddEngine = { addEngineDialog = true },
                modifier = Modifier.padding(padding)
            )
            SettingsSection.ADDRESS_BAR -> AddressBarSection(
                settings = settings,
                settingsVm = settingsVm,
                modifier = Modifier.padding(padding)
            )
            SettingsSection.PRIVACY -> PrivacySection(
                settings = settings,
                settingsVm = settingsVm,
                onClearData = { clearDialog = true },
                onOpenJsOptim = { section = SettingsSection.JS_OPTIM },
                modifier = Modifier.padding(padding)
            )
            SettingsSection.SECURITY_CHECK -> SecurityCheckSection(
                settings = settings,
                settingsVm = settingsVm,
                modifier = Modifier.padding(padding)
            )
            SettingsSection.DEFAULT_BROWSER -> DefaultBrowserSection(modifier = Modifier.padding(padding))
            SettingsSection.TABS -> TabsSection(
                settings = settings,
                settingsVm = settingsVm,
                modifier = Modifier.padding(padding)
            )
            SettingsSection.HOMEPAGE -> HomepageSection(
                settingsVm = settingsVm,
                settings = settings,
                modifier = Modifier.padding(padding)
            )
            SettingsSection.APPEARANCE -> AppearanceSection(
                settings = settings,
                settingsVm = settingsVm,
                modifier = Modifier.padding(padding)
            )
            SettingsSection.NOTIFICATIONS -> NotificationsSection(
                settings = settings,
                settingsVm = settingsVm,
                modifier = Modifier.padding(padding)
            )
            SettingsSection.LANGUAGE -> LanguageSection(
                settings = settings,
                settingsVm = settingsVm,
                modifier = Modifier.padding(padding)
            )
            SettingsSection.SITE -> SiteSection(
                settings = settings,
                settingsVm = settingsVm,
                modifier = Modifier.padding(padding)
            )
            SettingsSection.ACCESSIBILITY -> AccessibilitySection(
                settings = settings,
                settingsVm = settingsVm,
                modifier = Modifier.padding(padding)
            )
            SettingsSection.DOWNLOADS -> DownloadsSection(
                settings = settings,
                settingsVm = settingsVm,
                modifier = Modifier.padding(padding)
            )
            SettingsSection.ABOUT -> AboutSection(
                onDeveloperModeActivated = {
                    DiagnosticLogger.setDeveloperMode(context, true)
                    developerMode = true
                    mainVm.open(Screen.DIAGNOSTIC)
                },
                modifier = Modifier.padding(padding)
            )
            SettingsSection.JS_OPTIM -> JsOptimizationSection(
                settings = settings,
                settingsVm = settingsVm,
                modifier = Modifier.padding(padding)
            )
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
private fun RootSection(
    settings: BrowserSettings,
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    developerMode: Boolean,
    onSelect: (SettingsSection) -> Unit,
    onOpenDiagnostic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val q = query.text.trim().lowercase()
    val base = BASE_ITEMS.filter {
        q.isBlank() || it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
    }
    val advanced = ADVANCED_ITEMS.filter {
        q.isBlank() || it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
    }
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Rechercher dans les paramètres") },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        if (developerMode && ("diagnostic".contains(q) || q.isBlank())) {
            item {
                SettingsCard {
                    SettingsEntry(
                        "Diagnostic & Outils développeur",
                        "Journal temps réel, mémoire, WebView"
                    ) { onOpenDiagnostic() }
                }
            }
        }
        if (base.isNotEmpty()) {
            item {
                GroupHeader("Paramètres de base")
                SettingsCard {
                    base.forEach { item ->
                        SettingsEntry(item.title, entrySubtitle(item.destination, settings)) {
                            onSelect(item.destination)
                        }
                    }
                }
            }
        }
        if (advanced.isNotEmpty()) {
            item {
                GroupHeader("Paramètres avancés")
                SettingsCard {
                    advanced.forEach { item ->
                        SettingsEntry(item.title, entrySubtitle(item.destination, settings)) {
                            onSelect(item.destination)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun GroupHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column { content() }
    }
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
        if (subtitle.isNotBlank()) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

@Composable
private fun SectionNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
    )
}

@Composable
private fun SearchSection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    onAddEngine: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SettingsCard {
            settings.allEngines().forEach { engine ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { settingsVm.setSearchEngine(engine.id) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = settings.searchEngineId == engine.id,
                        onClick = { settingsVm.setSearchEngine(engine.id) }
                    )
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
        }
        Button(
            onClick = onAddEngine,
            modifier = Modifier.padding(16.dp)
        ) { Text("Ajouter un moteur de recherche personnalisé") }
    }
}

@Composable
private fun AddressBarSection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SectionNote("Choisissez l'emplacement de la barre d'adresse dans le navigateur.")
        PhoneIllustration(addressOnTop = settings.addressBarTop)
        SectionNote("Vous pouvez aussi appuyer de manière prolongée sur la barre d'adresse pour changer sa position.")
        SettingsCard {
            RadioRow("En haut", settings.addressBarTop) { settingsVm.setAddressBarTop(true) }
            RadioRow("En bas", !settings.addressBarTop) { settingsVm.setAddressBarTop(false) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PhoneIllustration(addressOnTop: Boolean) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .width(180.dp)
                .height(260.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            if (addressOnTop) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 6.dp)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 6.dp)
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                )
            }
        }
    }
}

@Composable
private fun PrivacySection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    onClearData: () -> Unit,
    onOpenJsOptim: () -> Unit,
    modifier: Modifier = Modifier
) {
    var guideOpen by remember { mutableStateOf(false) }
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        Text(
            "Confidentialité",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
        SettingsCard {
            SettingsEntry(
                "Supprimer les données de navigation",
                "Supprime l'historique, les cookies et les données des sites, vide le cache…"
            ) { onClearData() }
            SettingsEntry(
                "Guide sur la confidentialité",
                "Passez en revue les principaux paramètres de confidentialité et de sécurité"
            ) { guideOpen = !guideOpen }
            if (guideOpen) {
                SectionNote(
                    "• Blocage des traqueurs et publicités : activé dans Paramètres du site.\n" +
                        "• Navigation sécurisée : protège contre les sites dangereux.\n" +
                        "• HTTPS-First : force les connexions chiffrées.\n" +
                        "• Cookies tiers : contrôle le suivi inter-sites.\n" +
                        "• Navigation privée : aucun historique ni cookie persistant."
                )
            }
            RadioRow("Cookies tiers bloqués", settings.thirdPartyCookies == "block") {
                settingsVm.setThirdPartyCookies("block")
            }
            RadioRow("Cookies tiers autorisés", settings.thirdPartyCookies == "allow") {
                settingsVm.setThirdPartyCookies("allow")
            }
            RadioRow("Cookies tiers bloqués en navigation privée", settings.thirdPartyCookies == "block_private") {
                settingsVm.setThirdPartyCookies("block_private")
            }
            SettingsSwitch("Envoyer une requête \"Do Not Track\"", settings.doNotTrack) {
                settingsVm.setDoNotTrack(it)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Préchargement",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
        SettingsCard {
            RadioRow("Préchargement standard", settings.preloadPages == "standard") {
                settingsVm.setPreloadPages("standard")
            }
            RadioRow("Aucun préchargement", settings.preloadPages == "none") {
                settingsVm.setPreloadPages("none")
            }
        }
        Spacer(Modifier.height(8.dp))
        SettingsCard {
            SettingsSwitch(
                "Verrouiller les onglets de navigation privée quand vous fermez VibeChrome",
                settings.lockPrivateTabs
            ) { settingsVm.setLockPrivateTabs(it) }
            SectionNote("Utilise la biométrie ou le verrouillage de l'écran Android pour protéger vos onglets privés.")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Sécurité",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
        SettingsCard {
            RadioRow("Navigation sécurisée — Protection standard activée", settings.safeBrowsing) {
                settingsVm.setSafeBrowsing(true)
            }
            RadioRow("Aucune protection", !settings.safeBrowsing) {
                settingsVm.setSafeBrowsing(false)
            }
            SettingsSwitch("Toujours utiliser une connexion sécurisée (HTTPS)", settings.httpsOnly) {
                settingsVm.setHttpsOnly(it)
            }
            RadioRow("Utiliser un DNS sécurisé — Automatique", settings.secureDns == "auto") {
                settingsVm.setSecureDns("auto")
            }
            RadioRow("Cloudflare (1.1.1.1)", settings.secureDns == "cloudflare") {
                settingsVm.setSecureDns("cloudflare")
            }
            RadioRow("Google Public DNS (8.8.8.8)", settings.secureDns == "google") {
                settingsVm.setSecureDns("google")
            }
            RadioRow("Quad9 (9.9.9.9)", settings.secureDns == "quad9") {
                settingsVm.setSecureDns("quad9")
            }
            SectionNote("Le DNS sécurisé suit le paramètre \"DNS privé\" d'Android (Paramètres système → Réseau).")
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            SettingsEntry(
                "Optimisation et sécurité JavaScript",
                if (settings.jsOptimized) "Moteur JavaScript accéléré (JIT)" else "Moteur JavaScript durci"
            ) { onOpenJsOptim() }
        }
        Spacer(Modifier.height(8.dp))
        SettingsCard {
            SettingsSwitch("Blocage des traqueurs", settings.trackerBlocking) {
                settingsVm.setTrackerBlocking(it)
            }
            SettingsSwitch("Bloqueur de publicités uBlock (EasyList)", settings.adBlocking) {
                settingsVm.setAdBlocking(it)
            }
            SettingsSwitch("Bloquer les redirections publicitaires", settings.redirectBlocking) {
                settingsVm.setRedirectBlocking(it)
            }
            SettingsSwitch("Bloquer les fenêtres pop-up", !settings.popupsAllowed) {
                settingsVm.setPopupsAllowed(!it)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SecurityCheckSection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = context.applicationContext as com.vibechrome.app.VibeChromeApp
    val engine = app.extensionEngine
    val extensions = engine.extensions.collectAsState()

    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E3A2A))
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF81C995),
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Votre navigateur semble sûr",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        securityCheckSubtitle(settings),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB8C4BC)
                    )
                }
            }
        }
        Button(
            onClick = { settingsVm.runSecurityCheck() },
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Vérifier maintenant")
        }

        var checksOpen by remember { mutableStateOf(true) }
        TextButton(onClick = { checksOpen = !checksOpen }, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(if (checksOpen) "▼ Votre sécurité en un coup d'œil" else "▶ Votre sécurité en un coup d'œil")
        }
        if (checksOpen) {
            SettingsCard {
                SettingsEntry(
                    "VibeChrome est à jour",
                    "Version ${BuildInfo.VERSION_NAME}"
                ) { }
                SettingsEntry(
                    "La navigation sécurisée est " + if (settings.safeBrowsing) "activée" else "désactivée",
                    if (settings.safeBrowsing) "Protection standard activée" else "Activez-la dans Confidentialité et sécurité"
                ) { }
                SettingsEntry(
                    "Les autorisations semblent sûres",
                    sensitivePermissionsSummary(settings)
                ) { }
                val activeExts = extensions.value.filter { it.enabled }
                val extStatus = if (extensions.value.isEmpty()) {
                    "Aucune extension installée"
                } else {
                    val broken = activeExts.count { engine.readExtensionFile(it.id, "manifest.json") == null }
                    "${activeExts.size} extension(s) active(s)" + if (broken > 0) " — $broken illisible(s)" else ", fichiers vérifiés"
                }
                SettingsEntry("Les extensions installées sont vérifiées", extStatus) { }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun sensitivePermissionsSummary(settings: BrowserSettings): String {
    val granted = buildList {
        if (settings.locationAllowed) add("Localisation")
        if (settings.cameraAllowed) add("Caméra")
        if (settings.micAllowed) add("Micro")
        if (settings.notificationsAllowed) add("Notifications")
    }
    return if (granted.isEmpty()) "Aucune autorisation sensible accordée aux sites"
    else "Accordées aux sites : ${granted.joinToString(", ")}"
}

@Composable
private fun DefaultBrowserSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SectionNote("Pour définir VibeChrome comme navigateur par défaut, ouvrez les réglages système des applications par défaut.")
        SettingsCard {
            SettingsEntry(
                "Ouvrir les paramètres système",
                "Applications par défaut d'Android"
            ) {
                runCatching {
                    context.startActivity(
                        Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TabsSection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SectionNote("Aperçu en grille disponible via le compteur d'onglets carré dans la barre d'adresse.")
        SettingsCard {
            RadioRow("Jamais", settings.autoCloseTabs == "never") { settingsVm.setAutoCloseTabs("never") }
            RadioRow("Fermer après 1 jour d'inactivité", settings.autoCloseTabs == "day") { settingsVm.setAutoCloseTabs("day") }
            RadioRow("Fermer après 1 semaine d'inactivité", settings.autoCloseTabs == "week") { settingsVm.setAutoCloseTabs("week") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HomepageSection(
    settingsVm: SettingsViewModel,
    settings: BrowserSettings,
    modifier: Modifier = Modifier
) {
    var url by remember(settings.homepageUrl) { mutableStateOf(settings.homepageUrl) }
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        Text(
            "Style de la page d'accueil",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
        SettingsCard {
            RadioRow("Classique (Chrome)", settings.homeStyle != "discover") {
                settingsVm.setHomeStyle("chrome")
            }
            RadioRow("Discover (Google)", settings.homeStyle == "discover") {
                settingsVm.setHomeStyle("discover")
            }
        }
        Spacer(Modifier.height(8.dp))
        SectionNote("Le style Discover affiche un logo Google, une recherche plein écran, des raccourcis et des actualités à la une (flux Google Actualités).")
        Spacer(Modifier.height(16.dp))
        SettingsCard {
            SettingsSwitch("Afficher le bouton d'accueil", settings.homeButtonEnabled) {
                settingsVm.setHomeButtonEnabled(it)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("URL de la page d'accueil", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Vide = page d'accueil VibeChrome") },
            placeholder = { Text("https://exemple.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.padding(horizontal = 16.dp)) {
            Button(onClick = { settingsVm.setHomepageUrl(url) }) { Text("Enregistrer") }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = {
                url = ""
                settingsVm.setHomepageUrl("")
            }) { Text("Réinitialiser") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AppearanceSection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        Text(
            "Thème",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
        SettingsCard {
            RadioRow("Paramètre système par défaut", settings.themeMode == ThemeMode.SYSTEM) {
                settingsVm.setTheme(ThemeMode.SYSTEM)
            }
            RadioRow("Clair", settings.themeMode == ThemeMode.LIGHT) { settingsVm.setTheme(ThemeMode.LIGHT) }
            RadioRow("Sombre", settings.themeMode == ThemeMode.DARK) { settingsVm.setTheme(ThemeMode.DARK) }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Raccourci de la barre d'outils",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
        SectionNote("Bouton rapide affiché à gauche de la barre d'adresse.")
        SettingsCard {
            RadioRow("Nouvel onglet", settings.toolbarShortcut == "new_tab") { settingsVm.setToolbarShortcut("new_tab") }
            RadioRow("Partager", settings.toolbarShortcut == "share") { settingsVm.setToolbarShortcut("share") }
            RadioRow("Accueil", settings.toolbarShortcut == "home") { settingsVm.setToolbarShortcut("home") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun NotificationsSection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SettingsCard {
            SettingsSwitch("Téléchargements", settings.downloadNotifications) {
                settingsVm.setDownloadNotifications(it)
            }
            SettingsSwitch("Navigation privée active", settings.privateTabNotifications) {
                settingsVm.setPrivateTabNotifications(it)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LanguageSection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SectionNote("Préférence de langue (utilisée pour les requêtes web).")
        SettingsCard {
            AvailableLanguages.all.forEach { lang ->
                RadioRow(lang.label, settings.language == lang.code) { settingsVm.setLanguage(lang.code) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SiteSection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SettingsCard {
            SettingsSwitch("JavaScript", settings.javascriptEnabled) { settingsVm.setJavascript(it) }
            SettingsSwitch("Cookies", settings.cookiesEnabled) { settingsVm.setCookies(it) }
            SettingsSwitch("Fenêtres surgissantes (pop-ups)", settings.popupsAllowed) { settingsVm.setPopupsAllowed(it) }
            SettingsSwitch("Localisation", settings.locationAllowed) { settingsVm.setLocationAllowed(it) }
            SettingsSwitch("Caméra", settings.cameraAllowed) { settingsVm.setCameraAllowed(it) }
            SettingsSwitch("Microphone", settings.micAllowed) { settingsVm.setMicAllowed(it) }
            SettingsSwitch("Notifications", settings.notificationsAllowed) { settingsVm.setNotificationsAllowed(it) }
            SettingsSwitch("Mode ordinateur par défaut", settings.desktopByDefault) { settingsVm.setDesktopByDefault(it) }
            SettingsSwitch(
                "User-Agent navigateur (éviter \"navigateur intégré\")",
                settings.cleanUserAgent
            ) { settingsVm.setCleanUserAgent(it) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AccessibilitySection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        Text(
            "Zoom du texte : ${settings.textZoomPercent}%",
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Text(
            "Aperçu du texte",
            fontSize = 16.sp * (settings.textZoomPercent / 100f),
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Slider(
            value = settings.textZoomPercent.toFloat().coerceIn(75f, 150f),
            onValueChange = { settingsVm.setTextZoom(it.toInt()) },
            valueRange = 75f..150f,
            steps = 14,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(8.dp))
        SettingsCard {
            SettingsSwitch("Forcer le mode sombre sur les pages web", settings.forceDark) {
                settingsVm.setForceDark(it)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DownloadsSection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SettingsCard {
            SettingsEntry(
                "Emplacement d'enregistrement",
                "Dossier Téléchargements du système"
            ) { }
            SettingsSwitch("Demander où enregistrer chaque fichier", settings.askDownloadLocation) {
                settingsVm.setAskDownloadLocation(it)
            }
            SettingsSwitch("Télécharger uniquement en Wi-Fi", settings.downloadWifiOnly) {
                settingsVm.setDownloadWifiOnly(it)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun JsOptimizationSection(
    settings: BrowserSettings,
    settingsVm: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    var newException by remember { mutableStateOf("") }
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SectionNote(
            "Le moteur JavaScript de VibeChrome est V8, le moteur de Chrome : il compile à la volée (JIT) " +
                "pour accélérer l'exécution des sites. Le mode durci désactive les cookies tiers et force la " +
                "navigation sécurisée sur les sites hors exceptions, pour limiter la surface d'attaque."
        )
        SettingsCard {
            RadioRow(
                "Accélérer les sites avec le moteur JavaScript (JIT), mais rendre le navigateur légèrement moins résistant aux attaques",
                settings.jsOptimized
            ) { settingsVm.setJsOptimized(true) }
            RadioRow(
                "Ne pas accélérer les sites avec le moteur JavaScript, mais rendre le navigateur légèrement plus résistant aux attaques",
                !settings.jsOptimized
            ) { settingsVm.setJsOptimized(false) }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Exceptions (par domaine)",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = newException,
                onValueChange = { newException = it },
                label = { Text("exemple.com") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = {
                    settingsVm.addJsException(newException)
                    newException = ""
                },
                enabled = newException.isNotBlank()
            ) { Text("+ Ajouter") }
        }
        if (settings.jsExceptions.isNotEmpty()) {
            SettingsCard {
                settings.jsExceptions.forEach { domain ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(domain, modifier = Modifier.weight(1f))
                        TextButton(onClick = { settingsVm.removeJsException(domain) }) { Text("Retirer") }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AboutSection(onDeveloperModeActivated: () -> Unit, modifier: Modifier = Modifier) {
    var clicks by remember { mutableIntStateOf(0) }
    var activated by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf("") }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SettingsCard {
            SettingsEntry(
                "VibeChrome ${BuildInfo.VERSION_NAME} (${BuildInfo.VERSION_CODE})",
                "Navigateur Android natif avec moteur d'extensions hybride Chrome + Firefox."
            ) {
                if (activated) return@SettingsEntry
                clicks += 1
                if (clicks >= 5) {
                    activated = true
                    onDeveloperModeActivated()
                }
            }
        }
        SettingsCard {
            SettingsEntry(
                "Rechercher les mises à jour",
                when {
                    checking -> "Recherche en cours…"
                    updateInfo != null -> "VibeChrome ${updateInfo?.versionName} est disponible"
                    updateStatus.isNotBlank() -> updateStatus
                    else -> "Vérifie si une nouvelle version est disponible sur le site"
                }
            ) {
                if (checking) return@SettingsEntry
                checking = true
                updateInfo = null
                updateStatus = ""
                scope.launch {
                    val info = UpdateChecker.check()
                    checking = false
                    when {
                        info == null -> updateStatus = "Impossible de vérifier (réseau ?)"
                        UpdateChecker.isNewer(info.versionName, BuildInfo.VERSION_NAME) -> updateInfo = info
                        else -> updateStatus = "VibeChrome est à jour (${BuildInfo.VERSION_NAME})"
                    }
                }
            }
            updateInfo?.let { info ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Nouvelle version : ${info.versionName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (info.notes.isNotBlank()) {
                            Text(
                                info.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(onClick = { UpdateChecker.downloadApk(context, info) }) {
                        Text("Télécharger")
                    }
                }
            }
        }
        Text(
            when {
                activated -> "Mode développeur activé — ouverture du diagnostic…"
                clicks > 0 -> "Encore ${5 - clicks} clic(s) pour activer le mode développeur"
                else -> ""
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (clicks > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
        Spacer(Modifier.height(24.dp))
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
