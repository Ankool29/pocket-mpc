package com.ankool29.pocketmpc.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.DisposableEffect
import com.ankool29.pocketmpc.audio.Decodeur
import com.ankool29.pocketmpc.modele.Bibliotheque
import com.ankool29.pocketmpc.modele.EntreeFichier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import com.ankool29.pocketmpc.modele.Note
import com.ankool29.pocketmpc.modele.Inserts
import com.ankool29.pocketmpc.modele.Mod
import com.ankool29.pocketmpc.modele.Encodeur
import com.ankool29.pocketmpc.modele.Cible
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.text.style.TextOverflow
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import androidx.core.content.ContextCompat
import com.ankool29.pocketmpc.audio.Enregistreur
import com.ankool29.pocketmpc.audio.Traitement
import com.ankool29.pocketmpc.modele.Synthe
import com.ankool29.pocketmpc.modele.Gammes
import android.app.Activity
import com.ankool29.pocketmpc.modele.Projets
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import com.ankool29.pocketmpc.modele.Ligne
import com.ankool29.pocketmpc.modele.Sequenceur
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.luminance
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ankool29.pocketmpc.audio.Moteur
import com.ankool29.pocketmpc.modele.Decoupe
import com.ankool29.pocketmpc.modele.Projet
import com.ankool29.pocketmpc.modele.Quantif
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt

// ---------- Projets ----------

@Composable
internal fun PageProjets(projet: Projet) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var liste by remember { mutableStateOf(Projets.liste(ctx)) }
    var dialogue by remember { mutableStateOf<Pair<String, String>?>(null) } // (action, projet visé)
    var menu by remember { mutableStateOf<String?>(null) }
    var aExporter by remember { mutableStateOf<String?>(null) }
    var occupe by remember { mutableStateOf(false) }
    fun rafraichir() { liste = Projets.liste(ctx) }
    fun message(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()
    /** Change de projet : l'actuel est enregistré, l'app se relance sur l'autre. */
    fun basculer(nom: String) {
        projet.enregistrer()
        projet.gele = true
        Projets.definirCourant(ctx, nom)
        (ctx as? Activity)?.recreate()
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val nom = aExporter ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            occupe = true
            scope.launch {
                projet.enregistrer()
                val r = withContext(Dispatchers.IO) { runCatching { Projets.exporter(ctx, nom, uri) } }
                occupe = false
                message(r.fold({ "« $nom » exporté" }, { "Export impossible : ${it.message}" }))
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            occupe = true
            scope.launch {
                val base = runCatching {
                    ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull()?.substringBeforeLast('.') ?: "Importé"
                val r = withContext(Dispatchers.IO) { runCatching { Projets.importer(ctx, uri, base) } }
                occupe = false
                r.fold({ rafraichir(); message("Projet « $it » importé") }, { message("Import impossible : ${it.message}") })
            }
        }
    }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Couleurs.Ecran).padding(12.dp)) {
        Text("PROJET OUVERT", color = Couleurs.Texte2, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(projet.nom, color = Couleurs.Cyan, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Enregistré tout seul en quittant l'app et en changeant de projet.", color = Couleurs.Texte2, fontSize = 12.sp)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton("Enregistrer", Modifier.weight(1f), couleur = Couleurs.RougeSombre) { projet.enregistrer(); rafraichir(); message("« ${projet.nom} » enregistré") }
        Bouton("Enregistrer sous…", Modifier.weight(1.2f)) { dialogue = "sous" to projet.nom }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bouton("+ Nouveau projet", Modifier.weight(1.2f), couleur = Couleurs.RougeSombre) { dialogue = "nouveau" to "" }
        Bouton("Importer (.zip)", Modifier.weight(1f), active = !occupe) { importer.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
    }
    if (occupe) Aide("Patiente…")
    Titre("Projets (${liste.size})")
    for (p in liste) {
        val ouvert = p.nom == projet.nom
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (ouvert) Couleurs.RougeSombre else Couleurs.Pad)
                .clickable { menu = if (menu == p.nom) null else p.nom }.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.nom + if (ouvert) "  (ouvert)" else "", color = Couleurs.Texte, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        java.text.SimpleDateFormat("d MMM yyyy · HH:mm", java.util.Locale.FRANCE).format(java.util.Date(p.date)) + " · " + "%.1f Mo".format(p.octets / 1e6),
                        color = Couleurs.Texte2, fontSize = 12.sp,
                    )
                }
                Text(if (menu == p.nom) "▲" else "▼", color = Couleurs.Texte2, fontSize = 14.sp)
            }
            if (menu == p.nom) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!ouvert) Bouton("Ouvrir", Modifier.weight(1f), couleur = Couleurs.Rouge, taille = 13) { basculer(p.nom) }
                    Bouton("Renommer", Modifier.weight(1f), taille = 13) { dialogue = "renommer" to p.nom }
                    Bouton("Dupliquer", Modifier.weight(1f), taille = 13) { if (ouvert) projet.enregistrer(); Projets.dupliquer(ctx, p.nom, p.nom + " copie"); rafraichir() }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Bouton("Exporter (.zip)", Modifier.weight(1f), taille = 13, active = !occupe) { aExporter = p.nom; exporter.launch("${p.nom}.zip") }
                    if (!ouvert) Bouton("Supprimer", Modifier.weight(1f), couleur = Couleurs.PadVide, taille = 13) { dialogue = "supprimer" to p.nom }
                }
            }
        }
    }
    Aide("Les projets sont dans le stockage de l'app : ils disparaissent si tu la désinstalles. « Exporter » crée un .zip (projet + sons) dans le téléphone ou sur Drive, pour garder une copie ou le passer à un autre téléphone ; « Importer » le reprend.")

    dialogue?.let { (action, cible) ->
        if (action == "supprimer") {
            AlertDialog(
                onDismissRequest = { dialogue = null }, containerColor = Couleurs.Panneau,
                title = { Text("Supprimer « $cible » ?", color = Couleurs.Texte) },
                text = { Text("Le projet et ses sons seront effacés définitivement.", color = Couleurs.Texte2) },
                confirmButton = { TextButton(onClick = { Projets.supprimer(ctx, cible); dialogue = null; menu = null; rafraichir() }) { Text("Supprimer") } },
                dismissButton = { TextButton(onClick = { dialogue = null }) { Text("Annuler") } },
            )
        } else {
            var nom by remember(action, cible) { mutableStateOf(when (action) { "sous" -> "$cible copie"; "renommer" -> cible; else -> Projets.nomLibre(ctx, "Projet ${liste.size + 1}") }) }
            AlertDialog(
                onDismissRequest = { dialogue = null }, containerColor = Couleurs.Panneau,
                title = { Text(when (action) { "sous" -> "Enregistrer sous"; "renommer" -> "Renommer"; else -> "Nouveau projet" }, color = Couleurs.Texte) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = nom, onValueChange = { nom = it }, singleLine = true, label = { Text("Nom du projet") })
                        if (action == "nouveau") Aide("Le projet ouvert est enregistré, puis un projet vide s'ouvre (avec le kit d'usine sur la track 1).")
                        if (action == "sous") Aide("Une copie du projet est enregistrée sous ce nom, et c'est elle qui reste ouverte.")
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        dialogue = null
                        when (action) {
                            "nouveau" -> basculer(Projets.nouveau(ctx, nom))
                            "sous" -> { projet.enregistrer(); basculer(Projets.dupliquer(ctx, projet.nom, nom)) }
                            else -> {
                                if (cible == projet.nom) {
                                    projet.enregistrer()
                                    projet.gele = true // l'ancien dossier va changer de nom
                                    basculer(Projets.renommer(ctx, cible, nom))
                                } else { Projets.renommer(ctx, cible, nom); rafraichir() }
                            }
                        }
                    }) { Text("OK") }
                },
                dismissButton = { TextButton(onClick = { dialogue = null }) { Text("Annuler") } },
            )
        }
    }
}
