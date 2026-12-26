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

// ---------- Looper : 4 boucles à superposer, pads jouables dessous ----------

@Composable
internal fun ColumnScope.PageLooper(projet: Projet, etat: EtatUi) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("looper", Context.MODE_PRIVATE) }
    val rec = remember { Enregistreur() }
    var micro by remember { mutableStateOf(false) } // source : son de l'app ou entrée audio
    var permis by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permis = it; micro = it }
    var entree by remember { mutableStateOf<AudioDeviceInfo?>(null) }
    var gainDb by remember { mutableFloatStateOf(prefs.getFloat("gain", 0f)) }
    var entendre by remember { mutableStateOf(false) }
    var retardMs by remember { mutableFloatStateOf(prefs.getFloat("retard", -1f)) } // -1 : automatique
    var mesures by remember { mutableIntStateOf(prefs.getInt("mesures", 2)) } // 0 : libre
    var reglages by remember { mutableStateOf(false) }
    var details by remember { mutableIntStateOf(-1) }
    var etats by remember { mutableStateOf(Moteur.looperEtats()) }
    var compte by remember { mutableIntStateOf(0) }
    val retardAuto = etat.latence.coerceAtLeast(0f) + 30f
    val retard = if (retardMs < 0f) retardAuto else retardMs

    LaunchedEffect(Unit) { while (true) { withFrameNanos { }; etats = Moteur.looperEtats(); compte = Moteur.decompteRestant() } }
    LaunchedEffect(micro, permis, entree) { if (micro && permis) rec.ecouter(entree) else rec.arreterEcoute(); rec.monitoring = micro && permis }
    LaunchedEffect(gainDb) { rec.gain = Math.pow(10.0, gainDb / 20.0).toFloat() }
    LaunchedEffect(entendre, micro) { Moteur.monitorAudible(entendre && micro) }
    LaunchedEffect(retard) { Moteur.looperRetard(retard) }
    DisposableEffect(Unit) {
        onDispose {
            // La page quittée, l'entrée audio s'arrête : on termine proprement la couche en cours
            val e = Moteur.looperEtats()
            if (micro) for (i in 0 until Projet.NB_BOUCLES) if (e[8 * i].toInt() == Moteur.BOUCLE_DUB) Moteur.looperCommande(i, Moteur.CMD_FIN_DUB)
            rec.monitoring = false
            rec.arreterEcoute()
            Moteur.monitorAudible(false)
        }
    }
    fun message(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_LONG).show()

    EnTete(projet, etat, "Looper")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Choix("Son de l'app", !micro, Modifier.weight(1f), taille = 13) { micro = false }
        Choix("Micro / USB", micro, Modifier.weight(1f), taille = 13) { if (permis) micro = true else demande.launch(Manifest.permission.RECORD_AUDIO) }
        if (micro) Bouton("Réglages", Modifier.weight(0.8f), taille = 13) { reglages = true }
    }
    if (micro) rec.erreur?.let { Aide("Erreur : $it") }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("MESURES", color = Couleurs.Texte2, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        for (m in listOf(1, 2, 4, 8, 0)) Choix(if (m == 0) "Libre" else "$m", mesures == m, Modifier.weight(if (m == 0) 1.5f else 1f), taille = 13) { mesures = m; prefs.edit().putInt("mesures", m).apply() }
    }

    for (i in 0 until Projet.NB_BOUCLES) {
        val e = etats[8 * i].toInt()
        val joue = e == Moteur.BOUCLE_LECTURE || e == Moteur.BOUCLE_DUB
        val version = etats[8 * i + 4]
        val pics = remember(version, e == Moteur.BOUCLE_VIDE, e == Moteur.BOUCLE_PRISE) { if (e == Moteur.BOUCLE_VIDE || e == Moteur.BOUCLE_ARMEE || e == Moteur.BOUCLE_PRISE) FloatArray(0) else Moteur.looperApercu(i, 120) }
        Row(Modifier.fillMaxWidth().height(52.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            // Bouton principal : il dit toujours ce que fera l'appui
            val (texte, couleur) = when (e) {
                Moteur.BOUCLE_VIDE -> "● REC" to Couleurs.Rec
                Moteur.BOUCLE_ARMEE -> "ANNULER" to Couleurs.Jaune
                Moteur.BOUCLE_PRISE -> (if (etats[8 * i + 3] == 0f) "BOUCLER" else "ANNULER") to Couleurs.Rec
                Moteur.BOUCLE_DUB -> "FIN" to Couleurs.Rec
                else -> "+ COUCHE" to Couleurs.Pad
            }
            Bouton(texte, Modifier.width(82.dp).fillMaxHeight(), couleur = couleur, active = e != Moteur.BOUCLE_ARRET && e != Moteur.BOUCLE_PAUSE, taille = 13) {
                when (e) {
                    Moteur.BOUCLE_VIDE -> scope.launch(Dispatchers.Default) { Moteur.looperArmer(i, mesures, micro) }
                    Moteur.BOUCLE_ARMEE -> { if (compte > 0) Moteur.decompte(0, 120f); Moteur.looperCommande(i, Moteur.CMD_FIN_PRISE) }
                    Moteur.BOUCLE_PRISE -> Moteur.looperCommande(i, Moteur.CMD_FIN_PRISE)
                    Moteur.BOUCLE_LECTURE -> scope.launch(Dispatchers.Default) { Moteur.looperDub(i, micro) }
                    Moteur.BOUCLE_DUB -> Moteur.looperCommande(i, Moteur.CMD_FIN_DUB)
                }
            }
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(if (e == Moteur.BOUCLE_VIDE) Couleurs.PadVide else Couleurs.Ecran)
                    .border(1.dp, if (e == Moteur.BOUCLE_PRISE || e == Moteur.BOUCLE_DUB) Couleurs.Rec else Couleurs.Bord, RoundedCornerShape(8.dp))
                    .clickable(enabled = e >= Moteur.BOUCLE_LECTURE) { details = i },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val mid = size.height / 2
                    val x = etats[8 * i + 1].coerceIn(0f, 1f) * size.width
                    if (e == Moteur.BOUCLE_PRISE) drawRect(Couleurs.Rec.copy(alpha = 0.18f), Offset.Zero, Size(x, size.height))
                    val w = size.width / maxOf(1, pics.size)
                    val enc = if (joue) Couleurs.Onde else Couleurs.Texte2.copy(alpha = 0.5f)
                    pics.forEachIndexed { k, p -> val h = p.coerceAtMost(1f) * mid * projet.boucles[i].volume.coerceAtMost(1f); drawLine(enc, Offset((k + 0.5f) * w, mid - h), Offset((k + 0.5f) * w, mid + h), w * 0.7f) }
                    if (joue || e == Moteur.BOUCLE_PRISE) drawLine(if (e == Moteur.BOUCLE_LECTURE) Couleurs.Accent else Couleurs.Rec, Offset(x, 0f), Offset(x, size.height), 4f)
                }
                val duree = if (etats[8 * i + 3] > 0f) "${etats[8 * i + 3].toInt()} mes." else "%.1f s".format(etats[8 * i + 2])
                Text(
                    when (e) {
                        Moteur.BOUCLE_VIDE -> "Boucle ${i + 1} · vide"
                        Moteur.BOUCLE_ARMEE -> if (compte > 0) "Départ dans $compte" else "Attend la mesure…"
                        Moteur.BOUCLE_PRISE -> "Enregistre · $duree"
                        Moteur.BOUCLE_DUB -> "Ajoute une couche · $duree"
                        Moteur.BOUCLE_PAUSE -> "Boucle ${i + 1} · $duree · repart au PLAY"
                        Moteur.BOUCLE_ARRET -> "Boucle ${i + 1} · $duree · arrêtée"
                        else -> "Boucle ${i + 1} · $duree"
                    },
                    color = if (e == Moteur.BOUCLE_PRISE || e == Moteur.BOUCLE_DUB) Couleurs.Rec else Couleurs.Texte, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Bouton(if (joue) "■" else "▶", Modifier.width(44.dp).fillMaxHeight(), active = e >= Moteur.BOUCLE_LECTURE, taille = 13) {
                Moteur.looperCommande(i, if (joue) Moteur.CMD_ARRETER else Moteur.CMD_JOUER)
            }
        }
    }

    // ----- Pads de la track choisie
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        MenuValeur("${projet.tracks[projet.trackActive].nom} ▾", projet.tracksActives.map { projet.tracks[it].nom to it }, modifier = Modifier.weight(1.6f)) { projet.trackActive = it }
        if (projet.tracks[projet.trackActive].type == 0) for (b in 0 until 4) Choix(LETTRES[b].toString(), etat.banque == b, Modifier.weight(0.6f), taille = 13) { etat.banque = b }
    }
    GrillePads(projet, etat, Modifier.fillMaxWidth().weight(1f))

    if (details >= 0) DetailsBoucle(projet, details, etats, { message(it) }, scope) { details = -1 }
    if (reglages) Dialog(onDismissRequest = { reglages = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.94f).clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Titre("Entrée audio")
            Choix("Entrée par défaut", entree == null, Modifier.fillMaxWidth(), taille = 13) { entree = null }
            for (d in remember { rec.entrees(ctx) }) Choix(rec.nomEntree(d), entree?.id == d.id, Modifier.fillMaxWidth(), taille = 13) { entree = d }
            Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Couleurs.Ecran)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(rec.niveau.coerceIn(0f, 1f)).background(if (rec.niveau > 0.9f) Couleurs.Rec else Couleurs.Vert))
            }
            Reglage("Gain d'entrée", gainDb, -12f..24f, "%+.0f dB".format(gainDb), 0f) { gainDb = it; prefs.edit().putFloat("gain", it).apply() }
            Choix("M'entendre (casque filaire seulement)", entendre, Modifier.fillMaxWidth(), couleur = Couleurs.Vert, taille = 13) { entendre = !entendre }
            Titre("Calage")
            Choix("Retard automatique (${retardAuto.roundToInt()} ms)", retardMs < 0f, Modifier.fillMaxWidth(), taille = 13) { retardMs = -1f; prefs.edit().putFloat("retard", -1f).apply() }
            Reglage("Retard compensé", retard, 0f..400f, "${retard.roundToInt()} ms", retardAuto) { retardMs = it; prefs.edit().putFloat("retard", it).apply() }
            Aide("Si ta prise tombe en retard sur le rythme, augmente le retard compensé. Si elle tombe en avance, baisse-le. Il s'applique aux prises suivantes.")
            Bouton("Fermer", Modifier.fillMaxWidth(), taille = 13) { reglages = false }
        }
    }
}

/** Fenêtre d'une boucle : volume, dernière couche, copie vers un pad, effacer. */
@Composable
private fun DetailsBoucle(projet: Projet, i: Int, etats: FloatArray, message: (String) -> Unit, scope: CoroutineScope, fermer: () -> Unit) {
    val b = projet.boucles[i]
    val e = etats[8 * i].toInt()
    val bpm = etats[8 * i + 7]
    val mes = etats[8 * i + 3].toInt()
    var occupe by remember { mutableStateOf(false) }
    val pad = projet.padLibre()
    Dialog(onDismissRequest = fermer, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.94f).clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Titre("Boucle ${i + 1}")
            Text((if (mes > 0) "$mes mesure${if (mes > 1) "s" else ""} à ${"%.1f".format(bpm)} BPM" else "Libre") + " · %.1f s".format(etats[8 * i + 2]), color = Couleurs.Texte, fontSize = 13.sp)
            if (mes > 0 && abs(bpm - projet.sequence.bpm) > 0.05f) Aide("Le tempo de la séquence est de ${"%.1f".format(projet.sequence.bpm)} BPM : cette boucle garde le sien et ne sera plus calée.")
            Reglage("Volume", b.volume, 0f..1.5f, "${(b.volume * 100).roundToInt()} %", 1f) { b.volume = it; Moteur.looperVolume(i, it) }
            Bouton("Annuler ou rétablir la dernière couche", Modifier.fillMaxWidth(), active = etats[8 * i + 5] > 0.5f && !occupe, taille = 13) {
                occupe = true
                scope.launch { withContext(Dispatchers.Default) { Moteur.looperAnnuler(i) }; occupe = false }
            }
            Bouton(if (pad >= 0) "Copier dans le pad ${Projet.nomPad(pad)}" else "Copier dans un pad (choisis un kit avec un pad vide)", Modifier.fillMaxWidth(), active = pad >= 0 && !occupe && e != Moteur.BOUCLE_DUB, taille = 13) {
                occupe = true
                scope.launch {
                    val d = withContext(Dispatchers.IO) { Moteur.looperLire(i) }
                    if (d.isNotEmpty()) {
                        projet.chargerEchantillon(pad, d, Enregistreur.FREQ, "Boucle ${i + 1}")
                        message("Boucle ${i + 1} copiée dans ${Projet.nomPad(pad)}")
                    }
                    occupe = false
                    fermer()
                }
            }
            Bouton("Effacer la boucle", Modifier.fillMaxWidth(), couleur = Couleurs.Rec, active = !occupe, taille = 13) {
                scope.launch(Dispatchers.Default) { Moteur.looperVider(i) }
                fermer()
            }
            Bouton("Fermer", Modifier.fillMaxWidth(), taille = 13) { fermer() }
        }
    }
}
