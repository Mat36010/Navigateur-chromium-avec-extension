#!/usr/bin/env python3
"""Audit mensuel du site et des livrables VibeChrome.

Vérifie, sans dépendance externe (stdlib uniquement) :
  1. latest.json : JSON valide, version cohérente, APK joignable et non vide
  2. downloads.html / index.html : tous les liens .apk/.msi/.zip répondent HTTP 200
  3. archives/ (branche gh-pages) : chaque fichier archivé est lié, chaque lien
     d'archive pointe vers un fichier existant
  4. cohérence des versions : latest.json vs cartes de downloads.html/index.html

Sortie : rapport Markdown sur stdout et dans audit-report.md.
Code de sortie : 0 si tout va bien, 1 si au moins un problème critique.
"""
import json
import os
import re
import sys
import urllib.request
import urllib.error

BASE = "https://mat36010.github.io/Navigateur-chromium-avec-extension"
REPO = "Mat36010/Navigateur-chromium-avec-extension"
TIMEOUT = 30
HDRS = {"User-Agent": "VibeChrome-MonthlyAudit/1.0"}

critical = []
warnings = []


def fetch(url, method="GET"):
    req = urllib.request.Request(url, headers=HDRS, method=method)
    try:
        with urllib.request.urlopen(req, timeout=TIMEOUT) as r:
            return r.status, r.read()
    except urllib.error.HTTPError as e:
        return e.code, b""
    except Exception as e:  # réseau, DNS, timeout
        warnings.append(f"Requête impossible ({type(e).__name__}) : {url}")
        return 0, b""


def head(url):
    status, _ = fetch(url, method="HEAD")
    if status == 405:  # certains serveurs refusent HEAD
        status, _ = fetch(url)
    return status


def resolve(href):
    if href.startswith("http://") or href.startswith("https://"):
        return href
    if href.startswith("#"):
        return None
    return f"{BASE}/{href.lstrip('/')}"


def audit_manifest():
    print("## latest.json\n")
    status, body = fetch(f"{BASE}/latest.json")
    if status != 200:
        critical.append(f"latest.json injoignable (HTTP {status})")
        return None
    try:
        manifest = json.loads(body.decode("utf-8"))
    except Exception as e:
        critical.append(f"latest.json invalide : {e}")
        return None
    version = manifest.get("versionName")
    if not version:
        critical.append("latest.json : champ versionName manquant")
        return None
    apk_url = manifest.get("apkUrl")
    if not apk_url:
        critical.append("latest.json : champ apkUrl manquant")
    else:
        s = head(apk_url)
        if s != 200:
            critical.append(f"APK de la v{version} injoignable (HTTP {s}) : {apk_url}")
    print(f"- versionName : {version}, apkUrl : {apk_url}")
    return manifest


def audit_page_links(page, manifest):
    print(f"\n## Liens de {page}\n")
    status, body = fetch(f"{BASE}/{page}")
    if status != 200:
        critical.append(f"{page} injoignable (HTTP {status})")
        return set()
    html = body.decode("utf-8", errors="replace")
    hrefs = re.findall(r'href="([^"]+)"', html)
    downloadable = [h for h in hrefs if re.search(r"\.(apk|msi|zip)(\?|#|$)", h)]
    linked_archives = set()
    for href in sorted(set(downloadable)):
        url = resolve(href)
        if url is None:
            continue
        s = head(url)
        name = href.rsplit("/", 1)[-1]
        if s != 200:
            critical.append(f"{page} : lien mort (HTTP {s}) → {href}")
        if "archives/" in href:
            linked_archives.add(name)
        # cohérence de version : l'APK courant pointé par la page doit être celui du manifest
        if manifest and page == "index.html" and href.endswith(".apk") and "archives/" not in href:
            if manifest.get("apkUrl") and not href.endswith(os.path.basename(manifest["apkUrl"])):
                critical.append(
                    f"{page} : l'APK en avant ({href}) n'est pas celui de latest.json "
                    f"({os.path.basename(manifest['apkUrl'])})"
                )
    print(f"- {len(downloadable)} liens téléchargeables vérifiés")
    return linked_archives


def audit_archives(linked_from_downloads, linked_from_index):
    print("\n## Archives (branche gh-pages)\n")
    status, body = fetch(
        f"https://api.github.com/repos/{REPO}/contents/archives?ref=gh-pages"
    )
    if status != 200:
        warnings.append(f"Impossible de lister archives/ via l'API GitHub (HTTP {status})")
        return
    try:
        entries = json.loads(body.decode("utf-8"))
    except Exception:
        warnings.append("Réponse API GitHub archives/ illisible")
        return
    actual = {e["name"] for e in entries if e["type"] == "file"}
    linked = linked_from_downloads | linked_from_index
    for name in sorted(actual - linked):
        warnings.append(f"archive non liée sur le site : archives/{name}")
    for name in sorted(linked - actual):
        critical.append(f"lien d'archive sans fichier : archives/{name}")
    print(f"- {len(actual)} fichiers archivés, {len(linked)} liés")


def main():
    manifest = audit_manifest()
    linked_downloads = audit_page_links("downloads.html", manifest)
    linked_index = audit_page_links("index.html", manifest)
    audit_archives(linked_downloads, linked_index)

    print("\n## Résultat\n")
    report = ["# Audit mensuel VibeChrome\n"]
    if critical:
        report.append("## 🔴 Problèmes critiques\n")
        for c in critical:
            report.append(f"- {c}")
            print(f"CRITIQUE : {c}")
    if warnings:
        report.append("\n## 🟡 Avertissements\n")
        for w in warnings:
            report.append(f"- {w}")
            print(f"AVERTISSEMENT : {w}")
    if not critical and not warnings:
        report.append("\n✅ Aucun problème détecté.")
        print("OK : aucun problème détecté.")
    with open("audit-report.md", "w", encoding="utf-8") as f:
        f.write("\n".join(report) + "\n")
    return 1 if critical else 0


if __name__ == "__main__":
    sys.exit(main())
