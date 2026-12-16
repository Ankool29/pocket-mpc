package com.ankool29.pocketmpc.modele

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.mutableStateListOf

/** Un fichier ou un dossier vu par le Browser. */
class EntreeFichier(val nom: String, val docId: String, val dossier: Boolean, val uri: Uri)

/**
 * Accès aux dossiers de sons du téléphone pour le Browser. L'utilisateur choisit jusqu'à 5 dossiers
 * (comme les dossiers favoris de la MPC) ; l'app garde l'autorisation de les lire.
 */
class Bibliotheque(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("browser", Context.MODE_PRIVATE)
    val dossiers = mutableStateListOf<Uri>().apply {
        prefs.getString("dossiers", "").orEmpty().split("\n").filter { it.isNotBlank() }.forEach { add(Uri.parse(it)) }
    }
    private val extensions = setOf("wav", "mp3", "flac", "ogg", "aif", "aiff", "m4a", "aac", "opus")

    private fun sauver() = prefs.edit().putString("dossiers", dossiers.joinToString("\n")).apply()

    fun ajouter(arbre: Uri) {
        try {
            ctx.contentResolver.takePersistableUriPermission(arbre, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
            // autorisation déjà prise ou refusée : on tente quand même
        }
        if (arbre !in dossiers && dossiers.size < 5) {
            dossiers.add(arbre)
            sauver()
        }
    }

    fun retirer(arbre: Uri) {
        dossiers.remove(arbre)
        sauver()
        try {
            ctx.contentResolver.releasePersistableUriPermission(arbre, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
        }
    }

    fun racine(arbre: Uri): String = DocumentsContract.getTreeDocumentId(arbre)

    fun nom(arbre: Uri): String {
        val id = racine(arbre)
        try {
            ctx.contentResolver.query(DocumentsContract.buildDocumentUriUsingTree(arbre, id), arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.let { return it }
            }
        } catch (e: Exception) {
        }
        return id.substringAfterLast(':').substringAfterLast('/').ifBlank { "Dossier" }
    }

    /** Sous-dossiers puis sons du dossier [docId], triés par nom. */
    fun lister(arbre: Uri, docId: String): List<EntreeFichier> {
        val res = mutableListOf<EntreeFichier>()
        try {
            val enfants = DocumentsContract.buildChildDocumentsUriUsingTree(arbre, docId)
            val colonnes = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
            ctx.contentResolver.query(enfants, colonnes, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val nom = c.getString(1) ?: continue
                    val mime = c.getString(2).orEmpty()
                    val dossier = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    if (nom.startsWith(".")) continue
                    if (dossier || mime.startsWith("audio/") || nom.substringAfterLast('.', "").lowercase() in extensions) {
                        res.add(EntreeFichier(nom, id, dossier, DocumentsContract.buildDocumentUriUsingTree(arbre, id)))
                    }
                }
            }
        } catch (e: Exception) {
            // dossier illisible (autorisation perdue) : liste vide
        }
        return res.sortedWith(compareBy<EntreeFichier> { !it.dossier }.thenBy { it.nom.lowercase() })
    }
}
