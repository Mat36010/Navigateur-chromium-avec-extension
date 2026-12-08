package com.vibechrome.app.browser

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Bloqueur de publicités natif type uBlock Origin.
 *
 * Utilise une liste de règles réseau (EasyList + EasyPrivacy) embarquée dans
 * l'asset [ASSET], en syntaxe Adblock standard :
 *  - `||hote^`       : blocage par domaine (suffixe, frontière de label)
 *  - `||hote^chemin` : blocage domaine + motif de chemin (jokers * et ^)
 *  - `|http...`      : ancrage au début de l'URL
 *  - `motif`         : sous-chaîne
 *  - `@@motif`       : exception (ne jamais bloquer)
 * Options gérées : types de ressource (`$script,image,stylesheet,…`),
 * `third-party`/`first-party`, `popup`. Les options inconnues (dont `$important`,
 * parsé mais sans priorité spéciale) font ignorer la règle (aucun faux blocage).
 */
object AdBlockEngine {

    private const val ASSET = "easylist_mini.txt"

    private const val PARTY_ANY = 0
    private const val PARTY_THIRD = 1
    private const val PARTY_FIRST = 2

    /**
     * Motif compilé : suite d'atomes. Un atome est soit une chaîne littérale,
     * soit [SEP] (un séparateur `^`), soit [ANY] (joker `*`).
     */
    private class Compiled(val atoms: List<Any>)

    private val SEP = Any()
    private val ANY = Any()

    private class Rule(
        val host: String?,        // hôte ancré pour les règles || (null sinon)
        val compiled: Compiled,   // motif compilé (chemin ou URL complète)
        val hostOnly: Boolean,    // true = règle de domaine pur (`||hote^`)
        val types: Set<String>?,  // types de ressource exigés (null = tous)
        val party: Int,
        val isPopup: Boolean,
        val important: Boolean
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val parseMutex = Mutex()

    @Volatile private var ready = false

    private val blockHosts = HashSet<String>()
    private val hostPaths = HashMap<String, MutableList<Rule>>()
    private val genericRules = ArrayList<Rule>()
    private val exceptions = ArrayList<Rule>()
    private val popupRules = ArrayList<Rule>()

    private val blockedCount = AtomicLong(0)
    private val popupBlockedCount = AtomicInteger(0)

    val isReady: Boolean get() = ready
    val blockedTotal: Long get() = blockedCount.get()
    val popupsBlockedTotal: Int get() = popupBlockedCount.get()

    fun initAsync(context: Context) {
        if (ready) return
        scope.launch {
            parseMutex.withLock {
                if (ready) return@withLock
                runCatching {
                    val appContext = context.applicationContext
                    appContext.assets.open(ASSET).bufferedReader().useLines { lines ->
                        lines.forEach { line -> parseLine(line) }
                    }
                    ready = true
                }.onFailure {
                    android.util.Log.w("VibeChrome", "AdBlockEngine : liste illisible (${it.message})")
                }
            }
        }
    }

    // ---------------------------------------------------------------- parsing

    private fun parseLine(rawLine: String) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("!") || line.startsWith("[")) return

        var isException = false
        var body = line
        if (body.startsWith("@@")) {
            isException = true
            body = body.substring(2)
        }

        var types: MutableSet<String>? = null
        var party = PARTY_ANY
        var isPopup = false
        var important = false
        if ('$' in body) {
            val idx = body.lastIndexOf('$')
            val pattern = body.substring(0, idx)
            val opts = body.substring(idx + 1)
            if (pattern.isEmpty()) return
            for (opt in opts.lowercase().split(',')) {
                val negated = opt.startsWith("~")
                val o = if (negated) opt.substring(1) else opt
                when (o) {
                    "script", "image", "stylesheet", "xmlhttprequest", "subdocument",
                    "media", "font", "websocket", "other" -> {
                        if (types == null) types = HashSet()
                        types.add(if (negated) "~$o" else o)
                    }
                    "third-party" -> party = if (negated) PARTY_FIRST else PARTY_THIRD
                    "first-party" -> party = if (negated) PARTY_THIRD else PARTY_FIRST
                    "popup" -> if (!negated) isPopup = true
                    "important" -> if (!negated) important = true
                    else -> if (o.isNotEmpty()) return // option non gérée : règle ignorée
                }
            }
            body = pattern
        }

        var anchoredHost: String? = null
        if (body.startsWith("||")) {
            val rest = body.substring(2)
            val cut = rest.indexOfFirst { it == '/' || it == '^' || it == '*' || it == '|' }
            val host = if (cut == -1) rest else rest.substring(0, cut)
            if (host.isEmpty()) return
            if (host.contains('*')) return // joker dans l'hôte : trop ambigu, ignoré
            anchoredHost = host.lowercase()
            val rest2 = if (cut == -1) "" else rest.substring(cut)
            if (rest2.isEmpty() || rest2 == "^") {
                // domaine pur
                val rule = Rule(anchoredHost, Compiled(emptyList()), true, types, party, isPopup, important)
                when {
                    isException -> exceptions.add(rule)
                    isPopup -> popupRules.add(rule)
                    else -> blockHosts.add(anchoredHost)
                }
                return
            }
            val rule = Rule(anchoredHost, compile(rest2), false, types, party, isPopup, important)
            when {
                isException -> exceptions.add(rule)
                isPopup -> popupRules.add(rule)
                else -> hostPaths.getOrPut(anchoredHost) { ArrayList() }.add(rule)
            }
            return
        }
        if (body.startsWith("|")) {
            // ancrage début d'URL : conservé comme motif de sous-chaîne
            body = body.substring(1)
        }

        if (body.isEmpty() || body == "^") return
        val rule = Rule(null, compile(body), false, types, party, isPopup, important)
        when {
            isException -> exceptions.add(rule)
            isPopup -> popupRules.add(rule)
            else -> genericRules.add(rule)
        }
    }

    private fun compile(pattern: String): Compiled {
        val atoms = ArrayList<Any>()
        val sb = StringBuilder()
        for (c in pattern.lowercase()) {
            when (c) {
                '*' -> {
                    if (sb.isNotEmpty()) { atoms.add(sb.toString()); sb.clear() }
                    atoms.add(ANY)
                }
                '^' -> {
                    if (sb.isNotEmpty()) { atoms.add(sb.toString()); sb.clear() }
                    atoms.add(SEP)
                }
                else -> sb.append(c)
            }
        }
        if (sb.isNotEmpty()) atoms.add(sb.toString())
        return Compiled(atoms)
    }

    // ---------------------------------------------------------------- matching

    /**
     * Décide si une requête réseau doit être bloquée.
     * @param url URL de la requête
     * @param topUrl URL de la page hôte (peut être null)
     * @param accept entête Accept de la requête (peut être null)
     */
    fun shouldBlock(url: String, topUrl: String?, accept: String? = null): Boolean {
        if (!ready) return false
        val lower = url.lowercase()
        val host = Uri.parse(url).host?.lowercase() ?: return false
        val topHost = topUrl?.let { Uri.parse(it).host?.lowercase() }
        val isThird = topHost != null && topHost != host && !host.endsWith(".$topHost")

        // exceptions d'abord
        if (matchesAny(exceptions, lower, url, host, topHost, isThird, accept, popup = false)) {
            return false
        }

        // 1) blocage par domaine pur
        var h = host
        while (true) {
            if (blockHosts.contains(h)) { blockedCount.incrementAndGet(); return true }
            val dot = h.indexOf('.')
            if (dot <= 0) break
            h = h.substring(dot + 1)
        }

        // 2) domaine + chemin
        var found = false
        h = host
        while (!found) {
            hostPaths[h]?.let { rules ->
                for (rule in rules) {
                    if (optionsMatch(rule, host, topHost, isThird, accept) &&
                        matchCompiled(rule.compiled, lower, anchorEnd = false)) {
                        found = true
                        break
                    }
                }
            }
            if (found) break
            val dot = h.indexOf('.')
            if (dot <= 0) break
            h = h.substring(dot + 1)
        }
        if (found) { blockedCount.incrementAndGet(); return true }

        // 3) règles génériques
        for (rule in genericRules) {
            if (optionsMatch(rule, host, topHost, isThird, accept) &&
                matchCompiled(rule.compiled, lower, anchorEnd = false)) {
                blockedCount.incrementAndGet()
                return true
            }
        }
        return false
    }

    /**
     * Filtre des fenêtres pop-up : applique les règles `$popup` et bloque
     * tout pop-up pointant vers une source publicitaire connue.
     */
    fun shouldBlockPopup(url: String, topUrl: String?): Boolean {
        if (!ready) return false
        val lower = url.lowercase()
        val host = Uri.parse(url).host?.lowercase() ?: return false
        val topHost = topUrl?.let { Uri.parse(it).host?.lowercase() }
        val isThird = topHost != null && topHost != host && !host.endsWith(".$topHost")

        if (matchesAny(exceptions, lower, url, host, topHost, isThird, null, popup = true)) {
            return false
        }
        for (rule in popupRules) {
            val rh = rule.host
            if (rh != null && !hostMatches(host, rh)) continue
            if (!rule.hostOnly && !matchCompiled(rule.compiled, lower, anchorEnd = false)) continue
            if (optionsMatch(rule, host, topHost, isThird, null)) {
                popupBlockedCount.incrementAndGet()
                return true
            }
        }
        if (shouldBlock(url, topUrl, null)) {
            popupBlockedCount.incrementAndGet()
            return true
        }
        return false
    }

    private fun matchesAny(
        rules: List<Rule>, lower: String, url: String, host: String, topHost: String?,
        isThird: Boolean, accept: String?, popup: Boolean
    ): Boolean {
        for (rule in rules) {
            if (popup && !rule.isPopup) continue
            val rh = rule.host
            if (rh != null && !hostMatches(host, rh)) continue
            if (!rule.hostOnly && !matchCompiled(rule.compiled, lower, anchorEnd = false)) continue
            if (!rule.hostOnly && rh == null && rule.compiled.atoms.isEmpty()) continue
            if (optionsMatch(rule, host, topHost, isThird, accept)) return true
        }
        return false
    }

    private fun optionsMatch(
        rule: Rule, host: String, topHost: String?,
        isThird: Boolean, accept: String?
    ): Boolean {
        when (rule.party) {
            PARTY_THIRD -> if (!isThird) return false
            PARTY_FIRST -> if (isThird) return false
        }
        val types = rule.types ?: return true
        val inferred = inferTypes(host, accept) ?: return false // type inconnu : pas de blocage
        for (t in types) {
            if (t.startsWith("~")) {
                if (t.substring(1) in inferred) return false
            } else if (t !in inferred) return false
        }
        return true
    }

    /**
     * Déduit le type de ressource depuis l'entête Accept (fiable quand présent)
     * et de l'extension du fichier dans l'URL.
     */
    private fun inferTypes(host: String, accept: String?): Set<String>? {
        val types = HashSet<String>()
        val acceptLower = accept?.lowercase()
        if (acceptLower != null) {
            if ("image/" in acceptLower) types.add("image")
            if ("text/css" in acceptLower) types.add("stylesheet")
            if ("video/" in acceptLower || "audio/" in acceptLower) types.add("media")
            if ("font/" in acceptLower || "application/font" in acceptLower) types.add("font")
        }
        return if (types.isEmpty()) null else types
    }

    // ------------------------------------------------------------ motif -> URL

    /**
     * Vérifie que [compiled] matche [lower] (URL en minuscules).
     * Les atomes SEP matchent un caractère non alphanumérique ou la fin d'URL.
     */
    private fun matchCompiled(compiled: Compiled, lower: String, anchorEnd: Boolean): Boolean {
        return matchFrom(compiled.atoms, 0, lower, 0)
    }

    private fun matchFrom(atoms: List<Any>, ai: Int, url: String, ui: Int): Boolean {
        if (ai == atoms.size) return true // pas d'ancre de fin : correspondance par sous-chaîne
        val atom = atoms[ai]
        return when (atom) {
            is String -> {
                var idx = indexOfLiteral(url, atom, ui)
                while (idx != -1) {
                    if (matchFrom(atoms, ai + 1, url, idx + atom.length)) return true
                    idx = indexOfLiteral(url, atom, idx + 1)
                }
                false
            }
            ANY -> {
                for (j in ui..url.length) {
                    if (matchFrom(atoms, ai + 1, url, j)) return true
                }
                false
            }
            else -> { // SEP
                if (ui >= url.length) return matchFrom(atoms, ai + 1, url, ui)
                if (isSeparator(url[ui])) matchFrom(atoms, ai + 1, url, ui + 1) else false
            }
        }
    }

    private fun indexOfLiteral(url: String, lit: String, from: Int): Int {
        if (lit.isEmpty()) return from
        var i = from
        while (i <= url.length - lit.length) {
            if (url.regionMatches(i, lit, 0, lit.length)) return i
            i++
        }
        return -1
    }

    private fun isSeparator(c: Char): Boolean =
        !(c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '-' || c == '.' ||
            c == '%' || c == '_' || c == '~' || c == '+')

    private fun hostMatches(host: String, ruleHost: String): Boolean =
        host == ruleHost || host.endsWith(".$ruleHost")
}
