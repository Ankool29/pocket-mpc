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

// ---------- FX (provisoire : effets généraux et export) ----------

@Composable
internal fun PageFx(projet: Projet, etat: EtatUi) {
    if (etat.ongletFx == 1) { PageFxGeneral(projet); return }
    val t = projet.trackActive
    val tr = projet.tracks[t]
    Aide("Effets d'insert de ${tr.nom}, appliqués dans l'ordre 1 → 4, avant le fader. Les envois des pads partent avant les inserts, ceux de la track (Mixer) après.")
    tr.inserts.forEachIndexed { k, ins ->
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Couleurs.Pad).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${k + 1}", color = Couleurs.Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
                Box(Modifier.weight(1f)) {
                    MenuValeur(Inserts.NOMS[ins.type], Inserts.NOMS.mapIndexed { i, n -> n to i }, actif = ins.type != 0) { i ->
                        ins.choisir(i)
                        projet.appliquerInserts(t)
                    }
                }
                if (ins.type != 0) {
                    Choix(if (ins.actif) "ON" else "OFF", ins.actif, Modifier.width(64.dp), couleur = Couleurs.Vert, taille = 13) { ins.actif = !ins.actif; projet.appliquerInserts(t) }
                    Bouton("↑", Modifier.width(44.dp), active = k > 0) { echangerInserts(projet, t, k, k - 1) }
                }
            }
            if (ins.type != 0) {
                for (j in 0 until 6) {
                    if (Inserts.PARAMS[ins.type][j].isBlank()) continue
                    Reglage(Inserts.PARAMS[ins.type][j], ins.p[j], 0f..1f, Inserts.texte(ins.type, j, ins.p[j]), Inserts.DEFAUTS[ins.type][j]) {
                        ins.p[j] = it
                        Mod.apprendre(projet, Cible(2, t, k, j))
                        projet.appliquerInserts(t)
                    }
                }
            }
        }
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
