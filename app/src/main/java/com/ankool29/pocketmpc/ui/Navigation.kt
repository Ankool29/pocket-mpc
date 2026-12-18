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

// ---------- Pages secondaires ----------

@Composable
internal fun ColumnScope.PageSecondaire(projet: Projet, etat: EtatUi, bib: Bibliotheque) {
    EnTete(projet, etat, etat.page.titre, if (etat.page == Page.CHOP || etat.page == Page.BROWSER || etat.page == Page.SAMPLER) Page.PAD_EDIT else Page.PRINCIPALE,
        transport = etat.page !in setOf(Page.MUTE, Page.SEQUENCES, Page.MIXER, Page.MOD))
    // Les pages qui travaillent sur un pad montrent le pad choisi en haut, avec un menu de tous les pads.
    if (etat.page == Page.PAD_EDIT || etat.page == Page.CHOP || etat.page == Page.BROWSER || etat.page == Page.SAMPLER) SelecteurPad(projet, etat)
    Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)).background(Couleurs.Panneau)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (etat.page) {
                Page.TEMPO -> PageTempo(projet)
                Page.PAD_EDIT -> PagePadEdit(projet, etat)
                Page.CHOP -> PageChop(projet, etat)
                Page.PAD_MIX -> PagePadMix(projet, etat)
                Page.FX -> PageFx(projet, etat)
                Page.EDIT -> PageEditTrack(projet)
                Page.BROWSER -> PageBrowser(projet, etat, bib)
                Page.SAMPLER -> PageSampler(projet, etat)
                Page.SYNTH -> PageSynth(projet, etat)
                Page.PROJETS -> PageProjets(projet)
                Page.MUTE -> PageMute(projet, etat)
                Page.SEQUENCES -> PageSequences(projet, etat)
                Page.MIXER -> PageMixer(projet, etat)
                Page.MOD -> PageMod(projet, etat)
                else -> Aide("Les modulations arriveront ici.")
            }
        }
    }
    when (etat.page) {
        Page.PAD_EDIT -> if (projet.pads[projet.padChoisi(etat)].source != null) Onglets(listOf("Son", "Lecture", "Env.", "Couches"), etat.ongletPadEdit) { etat.ongletPadEdit = it }
        Page.PAD_MIX -> Onglets(listOf("Mixage", "Envois", "Filtre"), etat.ongletPadMix) { etat.ongletPadMix = it }
        Page.BROWSER -> BarreBrowser(projet, etat)
        Page.MOD -> Transport(projet, etat)
        Page.FX -> Onglets(listOf("Inserts", "Général"), etat.ongletFx) { etat.ongletFx = it }
        Page.MIXER -> {
            Onglets(listOf("Mixage", "Envois"), etat.ongletMixer) { etat.ongletMixer = it }
            Transport(projet, etat)
        }
        Page.SEQUENCES -> {
            Onglets(listOf("Séquences", "Song"), etat.ongletSeq) { etat.ongletSeq = it }
            Transport(projet, etat)
        }
        Page.MUTE -> {
            Onglets(listOf("Tracks", "Pads"), etat.ongletMute) { etat.ongletMute = it }
            Transport(projet, etat)
        }
        else -> {}
    }
}
