package com.vibe.chrome.extensions

import android.content.Context
import android.net.Uri
import com.vibe.chrome.diagnostics.DiagnosticCategory
import com.vibe.chrome.diagnostics.DiagnosticLevel
import com.vibe.chrome.diagnostics.DiagnosticRepository
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

sealed class ImportResult {
    data class Success(val extension: InstalledExtension) : ImportResult()
    data class Failure(val reason: String) : ImportResult()
}

class ExtensionImporter(private val context: Context) {

    fun importFromUri(uri: Uri): ImportResult {
        return try {
            val tempFile = copyToTemp(uri)
            try {
                val isXpi = uri.toString().lowercase().endsWith(".xpi") ||
                    tempFile.name.lowercase().endsWith(".xpi")
                if (isXpi || tempFile.name.lowercase().endsWith(".zip")) {
                    importArchive(tempFile)
                } else {
                    ImportResult.Failure("Format non supporté: ${tempFile.name} (attendu .zip ou .xpi)")
                }
            } finally {
                tempFile.delete()
            }
        } catch (error: Exception) {
            DiagnosticRepository.log(
                DiagnosticCategory.EXTENSION,
                DiagnosticLevel.ERROR,
                "Import échoué: ${error.message}"
            )
            ImportResult.Failure(error.message ?: "Erreur d'import")
        }
    }

    fun importArchive(archive: File): ImportResult {
        return try {
            val staging = File.createTempFile("extstage", ".dir", context.cacheDir)
            staging.delete()
            staging.mkdirs()
            val manifestFile = extractArchive(archive, staging)
                ?: return ImportResult.Failure("manifest.json introuvable dans l'archive")
            val manifestText = manifestFile.readText()
            val enabled = true
            val parsed = ManifestParser.parse(staging.absolutePath, manifestText, enabled)
            val finalDir = File(context.filesDir, "extensions/${parsed.id}")
            if (finalDir.exists()) {
                finalDir.deleteRecursively()
            }
            if (!staging.renameTo(finalDir)) {
                staging.copyRecursively(finalDir, overwrite = true)
                staging.deleteRecursively()
            }
            val installed = parsed.copy(directory = finalDir.absolutePath)
            DiagnosticRepository.log(
                "ext",
                "Import OK: ${installed.name} v${installed.version} (${installed.type}, id=${installed.id})"
            )
            ImportResult.Success(installed)
        } catch (error: Exception) {
            DiagnosticRepository.log(
                DiagnosticCategory.EXTENSION,
                DiagnosticLevel.ERROR,
                "Import d'archive échoué: ${error.message}"
            )
            ImportResult.Failure(error.message ?: "Archive invalide")
        }
    }

    fun importDirectory(directory: File): ImportResult {
        val manifestFile = File(directory, "manifest.json")
        if (!manifestFile.isFile) {
            return ImportResult.Failure("manifest.json introuvable dans ${directory.name}")
        }
        return try {
            val manifestText = manifestFile.readText()
            val parsed = ManifestParser.parse(directory.absolutePath, manifestText, true)
            val finalDir = File(context.filesDir, "extensions/${parsed.id}")
            if (finalDir.absolutePath == directory.absolutePath) {
                ImportResult.Success(parsed)
            } else {
                if (finalDir.exists()) finalDir.deleteRecursively()
                directory.copyRecursively(finalDir, overwrite = true)
                ImportResult.Success(parsed.copy(directory = finalDir.absolutePath))
            }
        } catch (error: Exception) {
            ImportResult.Failure(error.message ?: "Dossier invalide")
        }
    }

    private fun extractArchive(archive: File, targetDir: File): File? {
        var manifest: File? = null
        val canonicalTarget = targetDir.canonicalPath + File.separator
        ZipInputStream(archive.inputStream().buffered()).use { zipStream ->
            var entry: ZipEntry? = zipStream.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val outFile = safeTargetFile(targetDir, canonicalTarget, entry.name)
                    if (outFile != null) {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { output -> zipStream.copyTo(output) }
                        if (outFile.name == "manifest.json" && outFile.parentFile == targetDir) {
                            manifest = outFile
                        }
                    }
                }
                zipStream.closeEntry()
                entry = zipStream.nextEntry
            }
        }
        return manifest
    }

    private fun safeTargetFile(targetDir: File, canonicalTarget: String, entryName: String): File? {
        val cleaned = entryName.replace('\\', '/')
        if (cleaned.contains("..") || cleaned.startsWith("/")) {
            DiagnosticRepository.log("ext", "Entrée dangereuse bloquée (Zip Slip): $entryName")
            return null
        }
        val outFile = File(targetDir, cleaned)
        val canonicalOut = outFile.canonicalPath
        return if (canonicalOut.startsWith(canonicalTarget) || canonicalOut == targetDir.canonicalPath) {
            outFile
        } else {
            DiagnosticRepository.log("ext", "Chhors cible bloqué (Zip Slip): $entryName")
            null
        }
    }

    private fun copyToTemp(uri: Uri): File {
        val displayName = queryDisplayName(uri) ?: "import.bin"
        val safe = displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val temp = File(context.cacheDir, safe)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(temp).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("Impossible de lire $uri")
        return temp
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        } catch (error: Exception) {
            null
        }
    }

    companion object {
        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                var read = input.read(buffer)
                while (read >= 0) {
                    digest.update(buffer, 0, read)
                    read = input.read(buffer)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
