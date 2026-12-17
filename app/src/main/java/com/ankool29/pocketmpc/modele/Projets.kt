package com.ankool29.pocketmpc.modele

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Un projet de la bibliothèque. */
class InfoProjet(val nom: String, val date: Long, val octets: Long)

/**
 * Bibliothèque de projets : un dossier par projet dans le stockage de l'app (projet.json + sons/).
 * Le projet ouvert est retenu dans les préférences.
 */
object Projets {
    private const val PREF = "projets"

    fun racine(ctx: Context) = File(ctx.filesDir, "projets").apply { mkdirs() }

    fun nettoyer(nom: String) = nom.replace(Regex("[^\\p{L}\\p{N} _.-]"), "_").trim().trim('.').take(40).ifBlank { "Projet" }

    fun dossier(ctx: Context, nom: String) = File(racine(ctx), nom)

    /** Nom du projet ouvert. Au premier lancement, l'ancien projet unique devient « Mon projet ». */
    fun courant(ctx: Context): String {
        val prefs = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs.getString("courant", null)?.let { if (dossier(ctx, it).exists()) return it }
        val ancien = File(ctx.filesDir, "projet.json")
        val nom = if (ancien.exists()) {
            val d = dossier(ctx, nomLibre(ctx, "Mon projet")).apply { mkdirs() }
            ancien.renameTo(File(d, "projet.json"))
            File(ctx.filesDir, "sons").takeIf { it.exists() }?.renameTo(File(d, "sons"))
            d.name
        } else liste(ctx).firstOrNull()?.nom ?: nomLibre(ctx, "Projet 1").also { dossier(ctx, it).mkdirs() }
        definirCourant(ctx, nom)
        return nom
    }

    fun definirCourant(ctx: Context, nom: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("courant", nom).commit()
    }

    fun liste(ctx: Context): List<InfoProjet> =
        (racine(ctx).listFiles() ?: emptyArray()).filter { it.isDirectory }.map { d ->
            val j = File(d, "projet.json")
            InfoProjet(d.name, if (j.exists()) j.lastModified() else d.lastModified(), d.walkTopDown().filter { it.isFile }.sumOf { it.length() })
        }.sortedByDescending { it.date }

    fun nomLibre(ctx: Context, base: String): String {
        val b = nettoyer(base)
        if (!dossier(ctx, b).exists()) return b
        return (2..999).map { "$b $it" }.first { !dossier(ctx, it).exists() }
    }

    fun nouveau(ctx: Context, nom: String): String {
        val n = nomLibre(ctx, nom)
        dossier(ctx, n).mkdirs()
        return n
    }

    fun dupliquer(ctx: Context, de: String, vers: String): String {
        val n = nomLibre(ctx, vers)
        dossier(ctx, de).copyRecursively(dossier(ctx, n), overwrite = true)
        return n
    }

    fun renommer(ctx: Context, de: String, vers: String): String {
        val n = nettoyer(vers)
        if (n == de) return de
        val cible = nomLibre(ctx, n)
        dossier(ctx, de).renameTo(dossier(ctx, cible))
        if (courant(ctx) == de) definirCourant(ctx, cible)
        return cible
    }

    fun supprimer(ctx: Context, nom: String) {
        dossier(ctx, nom).deleteRecursively()
    }

    /** Exporte le projet en .zip (projet.json + sons) vers un fichier choisi dans le téléphone. */
    fun exporter(ctx: Context, nom: String, uri: Uri) {
        val d = dossier(ctx, nom)
        ctx.contentResolver.openOutputStream(uri)?.use { os ->
            ZipOutputStream(os.buffered()).use { zip ->
                d.walkTopDown().filter { it.isFile }.forEach { f ->
                    zip.putNextEntry(ZipEntry(f.relativeTo(d).path))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } ?: throw IllegalStateException("fichier inaccessible")
    }

    /** Importe un .zip exporté par Pocket MPC ; renvoie le nom du nouveau projet. */
    fun importer(ctx: Context, uri: Uri, nom: String): String {
        val n = nomLibre(ctx, nom)
        val d = dossier(ctx, n).apply { mkdirs() }
        try {
            ctx.contentResolver.openInputStream(uri)?.use { ins ->
                ZipInputStream(ins.buffered()).use { zip ->
                    while (true) {
                        val e = zip.nextEntry ?: break
                        val f = File(d, e.name)
                        if (!f.canonicalPath.startsWith(d.canonicalPath + File.separator)) continue // chemin piégé
                        if (e.isDirectory) f.mkdirs() else { f.parentFile?.mkdirs(); f.outputStream().use { zip.copyTo(it) } }
                    }
                }
            } ?: throw IllegalStateException("fichier inaccessible")
            if (!File(d, "projet.json").exists()) throw IllegalStateException("ce fichier n'est pas un projet Pocket MPC")
        } catch (e: Exception) {
            d.deleteRecursively()
            throw e
        }
        return n
    }
}
