package com.ankool29.pocketmpc.ui

import com.ankool29.pocketmpc.modele.ExportMpc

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

// ---------- Mixer des tracks ----------

@Composable
internal fun PageMixer(projet: Projet, etat: EtatUi) {
    val onglet = etat.ongletMixer
    val solo = projet.tracks.any { it.solo }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (t in projet.tracksActives) {
            val tr = projet.tracks[t]
            val choisie = t == projet.trackActive
            val forme = RoundedCornerShape(10.dp)
            Column(
                Modifier.width(88.dp).height(420.dp).clip(forme).background(if (choisie) Couleurs.AccentClair else Couleurs.Pad)
                    .border(2.dp, if (choisie) Couleurs.Accent else Couleurs.Bord, forme).padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // En-tête : touche pour rendre la track active
                Column(Modifier.fillMaxWidth().clickable { projet.trackActive = t }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconeTrack(tr.type, Modifier.size(16.dp))
                        Text("${t + 1}", color = Couleurs.Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(tr.nom, color = if (!tr.mute && (!solo || tr.solo)) Couleurs.Texte else Couleurs.Texte2, fontSize = 12.sp, maxLines = 1)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Choix("M", tr.mute, Modifier.weight(1f), couleur = Color(0xFFE0A020), taille = 13) { tr.mute = !tr.mute; projet.appliquerMix() }
                    Choix("S", tr.solo, Modifier.weight(1f), couleur = Color(0xFF2F8FE0), taille = 13) { tr.solo = !tr.solo; projet.appliquerMix() }
                }
                Choix("REC", tr.arme, Modifier.fillMaxWidth(), taille = 12) { tr.arme = !tr.arme }
                when (onglet) {
                    0 -> {
                        PanMini(tr.pan) { tr.pan = it; projet.appliquerMix(); Mod.apprendre(projet, Cible(1, t, 1)) }
                        FaderVumetre(tr.volume, etat.vu[t], Modifier.fillMaxWidth().weight(1f)) { tr.volume = it; projet.appliquerMix(); Mod.apprendre(projet, Cible(1, t, 0)) }
                    }
                    else -> Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BarreVerticale("RÉV.", tr.envRev, 0f..1f, pourcent(tr.envRev), 0f, Modifier.weight(1f).fillMaxHeight()) { tr.envRev = it; projet.appliquerMix(); Mod.apprendre(projet, Cible(1, t, 2)) }
                        BarreVerticale("DÉL.", tr.envDel, 0f..1f, pourcent(tr.envDel), 0f, Modifier.weight(1f).fillMaxHeight()) { tr.envDel = it; projet.appliquerMix(); Mod.apprendre(projet, Cible(1, t, 3)) }
                    }
                }
            }
        }
        // Tranche générale
        val forme = RoundedCornerShape(10.dp)
        Column(
            Modifier.width(88.dp).height(420.dp).clip(forme).background(Couleurs.Entete.copy(alpha = 0.35f)).border(2.dp, Couleurs.Entete, forme).padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("MASTER", color = Couleurs.Texte, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Général", color = Couleurs.Texte2, fontSize = 12.sp)
            if (onglet == 0) {
                val vol = projet.fx[Moteur.FX_VOLUME]
                FaderVumetre(vol / 0.8f, projet.tracksActives.maxOfOrNull { etat.vu[it] } ?: 0f, Modifier.fillMaxWidth().weight(1f)) { projet.reglerFx(Moteur.FX_VOLUME, it * 0.8f); Mod.apprendre(projet, Cible(3, 3)) }
            } else Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BarreVerticale("RÉV.", projet.fx[Moteur.FX_REV_TAILLE], 0f..1f, pourcent(projet.fx[Moteur.FX_REV_TAILLE]), 0.6f, Modifier.weight(1f).fillMaxHeight()) { projet.reglerFx(Moteur.FX_REV_TAILLE, it); Mod.apprendre(projet, Cible(3, 0)) }
                BarreVerticale("RET.", projet.fx[Moteur.FX_DEL_RETOUR], 0f..0.95f, pourcent(projet.fx[Moteur.FX_DEL_RETOUR]), 0.35f, Modifier.weight(1f).fillMaxHeight()) { projet.reglerFx(Moteur.FX_DEL_RETOUR, it); Mod.apprendre(projet, Cible(3, 2)) }
            }
        }
    }
    Aide(if (onglet == 0) "Une tranche par track : balance, volume et vumètre. Touche le nom pour rendre la track active. Le fader MASTER règle le volume général (0 dB = réglage d'origine)." else "Envois de la track vers la réverbe et le délai, ajoutés aux envois de chaque pad (Pad Mix). Sur MASTER : taille de la réverbe et retour du délai.")
}

// ---------- FX : inserts de la track, réglés dans une fenêtre « module » ----------

/** Familles d'effets : nom, couleur de façade, couleur des boutons, types. */
private val FAMILLES = listOf(
    Triple("Filtre & EQ", Color(0xFFE7EDF4) to Color(0xFF3D7EFF), listOf(1, 2)),
    Triple("Dynamique", Color(0xFFE9F1E4) to Color(0xFF2E9E5B), listOf(3, 25, 26, 12, 15)),
    Triple("Couleur", Color(0xFFF6E8DE) to Color(0xFFE06A2C), listOf(4, 21, 22, 23, 24, 5)),
    Triple("Modulation", Color(0xFFEDE7F5) to Color(0xFF8A5CD6), listOf(6, 7, 8, 14)),
    Triple("Espace", Color(0xFFE2F0EE) to Color(0xFF1F9C8F), listOf(9, 10, 11, 17, 18, 19, 20, 13)),
    Triple("Texture", Color(0xFFF3EFDF) to Color(0xFFB8901A), listOf(16)),
)

private fun famille(type: Int) = FAMILLES.firstOrNull { type in it.third } ?: FAMILLES[0]

@Composable
internal fun PageFx(projet: Projet, etat: EtatUi) {
    if (etat.ongletFx == 1) { PageFxGeneral(projet); return }
    val t = projet.trackActive
    val tr = projet.tracks[t]
    var ouvert by remember { mutableIntStateOf(-1) } // emplacement dont la fenêtre est ouverte
    var choix by remember { mutableStateOf(false) } // fenêtre « choisir un effet »
    Aide("Effets d'insert de ${tr.nom}, dans l'ordre 1 → 4, avant le fader. Touche un effet pour ouvrir son module.")
    tr.inserts.forEachIndexed { k, ins ->
        val (_, couleurs, _) = famille(ins.type)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (ins.type == 0) Couleurs.Pad else couleurs.first)
                .border(1.dp, Couleurs.Bord, RoundedCornerShape(10.dp)).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${k + 1}", color = if (ins.type == 0) Couleurs.Texte2 else couleurs.second, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
            if (ins.type == 0) {
                Bouton("+ Ajouter un effet", Modifier.weight(1f), taille = 13) { ouvert = k; choix = true }
            } else {
                Column(Modifier.weight(1f).clickable { ouvert = k; choix = false }) {
                    Text(Inserts.NOMS[ins.type], color = Couleurs.Texte, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        (0 until 6).filter { Inserts.PARAMS[ins.type][it].isNotBlank() }.take(3).joinToString(" · ") { "${Inserts.PARAMS[ins.type][it]} ${Inserts.texte(ins.type, it, ins.p[it])}" },
                        color = Couleurs.Texte2, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Choix(if (ins.actif) "ON" else "OFF", ins.actif, Modifier.width(56.dp), couleur = Couleurs.Vert, taille = 12) { ins.actif = !ins.actif; projet.appliquerInserts(t) }
                Bouton("↑", Modifier.width(40.dp), active = k > 0, taille = 13) { echangerInserts(projet, t, k, k - 1) }
            }
        }
    }
    if (ouvert >= 0) {
        val k = ouvert
        val ins = tr.inserts[k]
        Dialog(onDismissRequest = { ouvert = -1 }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxWidth(0.94f).heightIn(max = 620.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (choix || ins.type == 0) ChoixEffet(ins.type) { type ->
                    ins.choisir(type)
                    projet.appliquerInserts(t)
                    choix = false
                } else ModuleEffet(projet, t, k) { choix = true }
                Bouton("Fermer", Modifier.fillMaxWidth(), taille = 13) { ouvert = -1 }
            }
        }
    }
}

/** Fenêtre de choix : les effets rangés par famille. */
@Composable
private fun ChoixEffet(actuel: Int, choisir: (Int) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("CHOISIR UN EFFET", color = Couleurs.Texte, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        for ((nom, couleurs, types) in FAMILLES) {
            Text(nom.uppercase(), color = couleurs.second, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            types.chunked(2).forEach { ligne ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (ty in ligne) Box(
                        Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(8.dp)).background(if (ty == actuel) couleurs.second else couleurs.first)
                            .border(1.dp, couleurs.second.copy(alpha = 0.4f), RoundedCornerShape(8.dp)).clickable { choisir(ty) },
                        contentAlignment = Alignment.Center,
                    ) { Text(Inserts.NOMS[ty], color = if (ty == actuel) Color.White else Couleurs.Texte, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    if (ligne.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Le module d'un effet : façade aux couleurs de sa famille, boutons rotatifs avec leur valeur. */
@Composable
private fun ModuleEffet(projet: Projet, t: Int, k: Int, changer: () -> Unit) {
    val ins = projet.tracks[t].inserts[k]
    val (_, couleurs, _) = famille(ins.type)
    val encre = Color(0xFF26272A)
    Facade("${Inserts.NOMS[ins.type].uppercase()} · INSERT ${k + 1}", couleurs.first, encre) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Choix(if (ins.actif) "ON" else "BYPASS", ins.actif, Modifier.weight(1f), couleur = Couleurs.Vert, taille = 12) { ins.actif = !ins.actif; projet.appliquerInserts(t) }
            Bouton("Changer", Modifier.weight(1f), taille = 12) { changer() }
            Bouton("Retirer", Modifier.weight(1f), taille = 12) { ins.choisir(0); projet.appliquerInserts(t) }
        }
        val params = (0 until 6).filter { Inserts.PARAMS[ins.type][it].isNotBlank() }
        params.chunked(3).forEach { ligne ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (j in ligne) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Potard(Inserts.PARAMS[ins.type][j].uppercase(), ins.p[j], 0f..1f, Inserts.DEFAUTS[ins.type][j], 64.dp, couleurs.second, encre) {
                        ins.p[j] = it
                        Mod.apprendre(projet, Cible(2, t, k, j))
                        projet.appliquerInserts(t)
                    }
                    Text(Inserts.texte(ins.type, j, ins.p[j]), color = couleurs.second, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                repeat(3 - ligne.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text("Glisse un bouton vers le haut ou la droite pour le tourner, double-touche pour le réglage de départ.", color = encre.copy(alpha = 0.6f), fontSize = 11.sp)
    }
}

/** Échange deux inserts de la track (pour changer l'ordre). */
internal fun echangerInserts(projet: Projet, t: Int, a: Int, b: Int) {
    val ia = projet.tracks[t].inserts[a]
    val ib = projet.tracks[t].inserts[b]
    val type = ia.type; val actif = ia.actif; val p = ia.p.toList()
    ia.type = ib.type; ia.actif = ib.actif; for (j in 0 until 6) ia.p[j] = ib.p[j]
    ib.type = type; ib.actif = actif; for (j in 0 until 6) ib.p[j] = p[j]
    projet.appliquerInserts(t)
}

@Composable
internal fun PageFxGeneral(projet: Projet) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var occupe by remember { mutableStateOf(false) }
    var tours by remember { mutableIntStateOf(2) }
    var banque by remember { mutableIntStateOf(0) }
    fun message(t: String) = Toast.makeText(ctx, t, Toast.LENGTH_LONG).show()
    val lanceurWav = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        if (uri != null) {
            occupe = true
            scope.launch {
                val ok = projet.exporterWav(uri, false, tours)
                occupe = false
                message(if (ok) "Export terminé." else "Export impossible.")
            }
        }
    }
    val lanceurDossier = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            occupe = true
            scope.launch {
                val n = projet.exporterBanque(uri, projet.trackActive, banque)
                occupe = false
                message("$n sons exportés.")
            }
        }
    }
    var etapeMpc by remember { mutableStateOf("") }
    fun exportMpc(uri: Uri, kit: Boolean) {
        occupe = true
        scope.launch {
            val ex = ExportMpc(ctx, projet)
            val res = withContext(Dispatchers.IO) {
                try {
                    if (kit) ex.exporterKit(uri, projet.trackActive)
                    else ex.exporterProjet(uri) { t -> scope.launch { etapeMpc = t } }
                } catch (e: Exception) {
                    ExportMpc.Resultat(false, "Export impossible : ${e.message}")
                }
            }
            etapeMpc = ""
            occupe = false
            message(res.message)
        }
    }
    val lanceurMpc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) exportMpc(uri, false) }
    val lanceurKit = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) exportMpc(uri, true) }
    val fx = projet.fx
    Aide("Réverbe et délai communs, alimentés par les envois des pads et des tracks.")
    Titre("Réverbe")
    Reglage("Taille", fx[Moteur.FX_REV_TAILLE], 0f..1f, pourcent(fx[Moteur.FX_REV_TAILLE]), 0.6f) { projet.reglerFx(Moteur.FX_REV_TAILLE, it); Mod.apprendre(projet, Cible(3, 0)) }
    Reglage("Amorti", fx[Moteur.FX_REV_AMORTI], 0f..1f, pourcent(fx[Moteur.FX_REV_AMORTI]), 0.5f) { projet.reglerFx(Moteur.FX_REV_AMORTI, it); Mod.apprendre(projet, Cible(3, 1)) }
    Titre("Délai (calé sur le tempo)")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((t, nom) in listOf(96f to "1/4", 72f to "1/8.", 48f to "1/8", 24f to "1/16")) {
            Choix(nom, fx[Moteur.FX_DEL_TICKS] == t, Modifier.weight(1f)) { projet.reglerFx(Moteur.FX_DEL_TICKS, t) }
        }
    }
    Reglage("Retour", fx[Moteur.FX_DEL_RETOUR], 0f..0.9f, pourcent(fx[Moteur.FX_DEL_RETOUR]), 0.35f) { projet.reglerFx(Moteur.FX_DEL_RETOUR, it); Mod.apprendre(projet, Cible(3, 2)) }
    Reglage("Volume général", fx[Moteur.FX_VOLUME], 0f..1.2f, pourcent(fx[Moteur.FX_VOLUME]), 0.8f) { projet.reglerFx(Moteur.FX_VOLUME, it); Mod.apprendre(projet, Cible(3, 3)) }
    Titre("Export WAV (48 kHz, 16 bits)")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Boucles", color = Couleurs.Texte2, fontSize = 14.sp)
        for (t in listOf(1, 2, 4, 8)) Choix("$t", tours == t, Modifier.weight(1f)) { tours = t }
    }
    Bouton("Exporter ${projet.nomSequence(projet.seqCourante)}", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre, active = !occupe) {
        lanceurWav.launch("${projet.nomSequence(projet.seqCourante)}.wav")
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Banque", color = Couleurs.Texte2, fontSize = 14.sp)
        for (b in 0 until 4) Choix(LETTRES[b].toString(), banque == b, Modifier.weight(1f)) { banque = b }
    }
    Bouton("Exporter les pads de la banque ${LETTRES[banque]}", Modifier.fillMaxWidth(), couleur = Couleurs.RougeSombre, active = !occupe) {
        lanceurDossier.launch(null)
    }
    Aide(if (occupe) "Export en cours…" else "Un WAV par pad de la track active, avec ses réglages, à charger sur ta MPC One+.")

    Titre("Vers la MPC")
    Bouton("Exporter le projet (.xpj)", Modifier.fillMaxWidth(), couleur = Couleurs.Accent, active = !occupe) { lanceurMpc.launch(null) }
    Bouton("Exporter le kit de la track active (.xpm)", Modifier.fillMaxWidth(), active = !occupe) { lanceurKit.launch(null) }
    Aide(etapeMpc.ifBlank { "Choisis un dossier (carte SD ou clé USB de la MPC, ou le téléphone). Le projet arrive en <nom>.xpj avec son dossier <nom>_[ProjectData] : garde-les côte à côte. Les tracks de batterie gardent leurs notes ; les synthés deviennent des pistes audio rendues séquence par séquence." })
}

// ---------- Édit (paramètres de la track) ----------

@Composable
internal fun PageEditTrack(projet: Projet) {
    val track = projet.tracks[projet.trackActive]
    var nom by remember(projet.trackActive) { mutableStateOf(track.nom) }
    Titre("Nom de la track")
    OutlinedTextField(
        value = nom, singleLine = true, modifier = Modifier.fillMaxWidth(),
        onValueChange = { nom = it; if (it.isNotBlank()) track.nom = it.trim() },
    )
    Titre("Type de track")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NOMS_TYPES.forEachIndexed { i, t -> Choix(t, track.type == i, Modifier.weight(1f)) { track.type = i } }
    }
    Aide(
        if (track.type == 0) "Drum kit : 64 pads (4 banques), chacun avec son propre son."
        else "Keygroup : en attendant les moteurs de synthèse, les pads jouent le son du pad A1 en gamme chromatique.",
    )
}
