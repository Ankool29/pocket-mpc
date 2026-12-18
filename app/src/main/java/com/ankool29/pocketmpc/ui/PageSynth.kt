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

// ---------- Façades des instruments (inspirées des modules, dessins originaux) ----------

internal data class Quad(val a: String, val b: Boolean, val c: Color, val d: () -> Unit)

/** Bouton rotatif : glisser vers le haut ou la droite pour monter, double-toucher pour la valeur par défaut. */
@Composable
internal fun Potard(
    nom: String, valeur: Float, plage: ClosedFloatingPointRange<Float>, defaut: Float, taille: androidx.compose.ui.unit.Dp,
    capuchon: Color, texte: Color, entier: Boolean = false, changer: (Float) -> Unit,
) {
    val v by rememberUpdatedState(valeur)
    val ch by rememberUpdatedState(changer)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.size(taille)
                .pointerInput("tap") { detectTapGestures(onDoubleTap = { ch(defaut) }) }
                .pointerInput("drag") {
                    var courant = 0f
                    detectDragGestures(onDragStart = { courant = v }) { c, d ->
                        c.consume()
                        courant = (courant + (d.x - d.y) / 220.dp.toPx() * (plage.endInclusive - plage.start)).coerceIn(plage.start, plage.endInclusive)
                        ch(if (entier) Math.round(courant).toFloat() else courant)
                    }
                },
        ) {
            val r = size.minDimension / 2f
            val f = ((v - plage.start) / (plage.endInclusive - plage.start)).coerceIn(0f, 1f)
            for (k in 0..10) { // graduations
                val a = Math.toRadians(135.0 + 27.0 * k)
                drawLine(texte.copy(alpha = 0.5f), center + Offset((r * 0.86f * kotlin.math.cos(a)).toFloat(), (r * 0.86f * kotlin.math.sin(a)).toFloat()), center + Offset((r * kotlin.math.cos(a)).toFloat(), (r * kotlin.math.sin(a)).toFloat()), 1.5f)
            }
            drawCircle(Color.Black.copy(alpha = 0.25f), r * 0.80f, center + Offset(0f, 3f))
            drawCircle(Color(0xFF1E1E20), r * 0.80f)
            drawCircle(capuchon, r * 0.62f)
            val a = Math.toRadians(135.0 + 270.0 * f)
            drawLine(if (capuchon.luminance() > 0.5f) Color.Black else Color.White, center + Offset((r * 0.15f * kotlin.math.cos(a)).toFloat(), (r * 0.15f * kotlin.math.sin(a)).toFloat()), center + Offset((r * 0.74f * kotlin.math.cos(a)).toFloat(), (r * 0.74f * kotlin.math.sin(a)).toFloat()), 4f, StrokeCap.Round)
        }
        Text(nom, color = texte, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 11.sp)
    }
}

/** Panneau de façade : fond, titre gravé. */
@Composable
internal fun Facade(titre: String, fond: Color, encre: Color, contenu: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(fond).border(1.dp, Color.Black.copy(alpha = 0.4f), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(encre.copy(alpha = 0.6f)))
            Text(titre, color = encre, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.weight(1f).padding(horizontal = 8.dp), textAlign = TextAlign.Center)
            Box(Modifier.size(7.dp).clip(CircleShape).background(encre.copy(alpha = 0.6f)))
        }
        contenu()
    }
}

@Composable
internal fun Led(allumee: Boolean, couleur: Color, taille: androidx.compose.ui.unit.Dp = 12.dp, onClick: (() -> Unit)? = null) {
    Box(
        Modifier.size(taille).clip(CircleShape).background(if (allumee) couleur else Color(0xFF3A3A3A)).border(1.dp, Color.Black.copy(alpha = 0.5f), CircleShape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
    )
}

/** Bouton poussoir de façade. */
@Composable
internal fun Poussoir(texte: String, encre: Color, onClick: () -> Unit) {
    Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF2B2B2D)).border(2.dp, Color(0xFF8A8A8A), CircleShape).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Text(texte, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

internal val COULEURS_BANQUES = listOf(Color(0xFFFFB020), Color(0xFF39D353), Color(0xFFFF4040))

/** Façade du macro-oscillateur (moteur Plaits). */
@Composable
internal fun FacadePlaits(s: List<Float>, regler: (Int, Float) -> Unit) {
    val encre = Color(0xFF26272A)
    val m = s[Synthe.MOTEUR].roundToInt().coerceIn(0, 23)
    val banque = m / 8
    Facade("MACRO OSCILLATEUR", Color(0xFFE4E4E0), encre) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Poussoir("◀", encre) { regler(Synthe.MOTEUR, ((m + 23) % 24).toFloat()) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { for (i in 0 until 8) Led(i == m % 8, COULEURS_BANQUES[banque], 14.dp) { regler(Synthe.MOTEUR, (banque * 8 + i).toFloat()) } }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (b in 0 until 3) Box(Modifier.size(width = 26.dp, height = 8.dp).clip(RoundedCornerShape(4.dp)).background(if (b == banque) COULEURS_BANQUES[b] else COULEURS_BANQUES[b].copy(alpha = 0.25f)).clickable { regler(Synthe.MOTEUR, (b * 8 + m % 8).toFloat()) })
                }
                Text(Synthe.MOTEURS[m].first, color = encre, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Poussoir("▶", encre) { regler(Synthe.MOTEUR, ((m + 1) % 24).toFloat()) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("FRÉQUENCE", s[Synthe.TRANSPO], -24f..24f, 0f, 84.dp, Color(0xFFF2F2F2), encre, entier = true) { regler(Synthe.TRANSPO, it) }
            Potard("HARMONIQUES", s[Synthe.HARMO], 0f..1f, 0.5f, 84.dp, Color(0xFFF2F2F2), encre) { regler(Synthe.HARMO, it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("TIMBRE", s[Synthe.TIMBRE], 0f..1f, 0.5f, 62.dp, Color(0xFFE85A4F), encre) { regler(Synthe.TIMBRE, it) }
            Potard("MORPH", s[Synthe.MORPH], 0f..1f, 0.5f, 62.dp, Color(0xFFE85A4F), encre) { regler(Synthe.MORPH, it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("DÉCLIN", s[Synthe.DECLIN], 0f..1f, 0.5f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.DECLIN, it) }
            Potard("COULEUR", s[Synthe.COULEUR], 0f..1f, 0.5f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.COULEUR, it) }
            Potard("OUT/AUX", s[Synthe.AUX], 0f..1f, 0f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.AUX, it) }
            Potard("VOLUME", s[Synthe.VOLUME], 0f..1f, 0.8f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.VOLUME, it) }
        }
        Text(Synthe.MOTEURS[m].second, color = encre.copy(alpha = 0.7f), fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

internal val COULEURS_MODELES = listOf(Color(0xFF39D353), Color(0xFFFFB020), Color(0xFFFF4040), Color(0xFF4FB3FF), Color(0xFFC77DFF), Color(0xFFF2F2F2))

/** Façade du résonateur (moteur Rings). */
@Composable
internal fun FacadeRings(s: List<Float>, regler: (Int, Float) -> Unit) {
    val encre = Color(0xFF26272A)
    val mr = s[Synthe.MODELE_RINGS].roundToInt().coerceIn(0, 5)
    val poly = s[Synthe.POLY_RINGS].roundToInt().coerceIn(0, 2)
    Facade("RÉSONATEUR", Color(0xFFDADAD5), encre) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { for (i in 0 until 3) Led(i <= poly, Color(0xFF39D353), 10.dp) }
                Poussoir("${listOf(1, 2, 4)[poly]}", encre) { regler(Synthe.POLY_RINGS, ((poly + 1) % 3).toFloat()) }
                Text("POLYPHONIE", color = encre, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Led(true, COULEURS_MODELES[mr], 12.dp)
                Poussoir("M", encre) { regler(Synthe.MODELE_RINGS, ((mr + 1) % 6).toFloat()) }
                Text(Synthe.MODELES_RINGS[mr].first.uppercase(), color = encre, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("FRÉQUENCE", s[Synthe.TRANSPO], -24f..24f, 0f, 80.dp, Color(0xFFF2F2F2), encre, entier = true) { regler(Synthe.TRANSPO, it) }
            Potard("STRUCTURE", s[Synthe.HARMO], 0f..1f, 0.3f, 80.dp, Color(0xFFF2F2F2), encre) { regler(Synthe.HARMO, it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("BRILLANCE", s[Synthe.TIMBRE], 0f..1f, 0.6f, 58.dp, Color(0xFF4FB3FF), encre) { regler(Synthe.TIMBRE, it) }
            Potard("AMORTISS.", s[Synthe.MORPH], 0f..1f, 0.55f, 58.dp, Color(0xFF4FB3FF), encre) { regler(Synthe.MORPH, it) }
            Potard("POSITION", s[Synthe.DECLIN], 0f..1f, 0.3f, 58.dp, Color(0xFF4FB3FF), encre) { regler(Synthe.DECLIN, it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Potard("LARGEUR", s[Synthe.AUX], 0f..1f, 0.6f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.AUX, it) }
            Potard("VÉL→BRILL.", s[Synthe.VEL_TIMBRE], 0f..1f, 0.3f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.VEL_TIMBRE, it) }
            Potard("VOLUME", s[Synthe.VOLUME], 0f..1f, 0.8f, 42.dp, Color(0xFF8A8A8A), encre) { regler(Synthe.VOLUME, it) }
        }
        Text(Synthe.MODELES_RINGS[mr].second, color = encre.copy(alpha = 0.7f), fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

/** Façade de l'Acid 303 : panneau argenté, boutons noirs en ligne. */
@Composable
internal fun FacadeAcid(s: List<Float>, regler: (Int, Float) -> Unit) {
    val encre = Color(0xFF1B1B1D)
    Facade("ACID 303", Color(0xFFC8C9CC), encre) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF2A2A2C)))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Potard("TUNING", s[Synthe.TRANSPO], -24f..24f, 0f, 50.dp, Color(0xFF151517), encre, entier = true) { regler(Synthe.TRANSPO, it) }
            Potard("CUT OFF", s[Synthe.HARMO], 0f..1f, 0.35f, 50.dp, Color(0xFF151517), encre) { regler(Synthe.HARMO, it) }
            Potard("RESO", s[Synthe.TIMBRE], 0f..1f, 0.7f, 50.dp, Color(0xFF151517), encre) { regler(Synthe.TIMBRE, it) }
            Potard("ENV MOD", s[Synthe.MORPH], 0f..1f, 0.6f, 50.dp, Color(0xFF151517), encre) { regler(Synthe.MORPH, it) }
            Potard("DECAY", s[Synthe.DECLIN], 0f..1f, 0.25f, 50.dp, Color(0xFF151517), encre) { regler(Synthe.DECLIN, it) }
            Potard("ACCENT", s[Synthe.COULEUR], 0f..1f, 0.6f, 50.dp, Color(0xFF151517), encre) { regler(Synthe.COULEUR, it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            // Inverseur de forme d'onde
            val carre = s[Synthe.AUX] >= 0.5f
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("⩘", color = encre, fontSize = 14.sp)
                    Box(Modifier.size(width = 44.dp, height = 22.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF2A2A2C)).clickable { regler(Synthe.AUX, if (carre) 0f else 1f) }, contentAlignment = if (carre) Alignment.CenterEnd else Alignment.CenterStart) {
                        Box(Modifier.padding(3.dp).size(16.dp).clip(CircleShape).background(Color(0xFFE6E6E6)))
                    }
                    Text("⊓", color = encre, fontSize = 14.sp)
                }
                Text("WAVEFORM", color = encre, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Potard("SLIDE", s[Synthe.GLISSE], 0f..1f, 0.3f, 44.dp, Color(0xFF151517), encre) { regler(Synthe.GLISSE, it) }
            Potard("VOLUME", s[Synthe.VOLUME], 0f..1f, 0.8f, 44.dp, Color(0xFF151517), encre) { regler(Synthe.VOLUME, it) }
        }
        Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF2A2A2C)))
    }
}

// ---------- Synthé Plaits (tracks keygroup) ----------

/** Bouton rotatif avec sa valeur affichée dessous. */
@Composable
internal fun PotardV(
    nom: String, valeur: Float, plage: ClosedFloatingPointRange<Float>, defaut: Float, taille: androidx.compose.ui.unit.Dp,
    capuchon: Color, encre: Color, texte: String, modifier: Modifier = Modifier, entier: Boolean = false, changer: (Float) -> Unit,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Potard(nom, valeur, plage, defaut, taille, capuchon, encre, entier, changer)
        Text(texte, color = encre.copy(alpha = 0.75f), fontSize = 10.sp, maxLines = 1)
    }
}

/** Section de façade : titre gravé et une rangée de boutons. */
@Composable
private fun SectionVA(titre: String, encre: Color, contenu: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.45f)).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(titre, color = encre, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top, content = contenu)
    }
}

/** Façade du polysynthé analogique : oscillateurs, filtre, enveloppes, LFO, jeu. */
@Composable
internal fun FacadeAnalogique(s: List<Float>, regler: (Int, Float) -> Unit) {
    val encre = Color(0xFF26272A)
    val bleu = Color(0xFF3D7EFF)
    val orange = Color(0xFFE06A2C)
    val gris = Color(0xFF6B6E76)
    val formes = listOf("Triangle", "Scie", "Impulsion")
    fun pc(v: Float) = "${(v * 100).roundToInt()} %"
    fun sec(v: Float) = if (v < 1f) "${(v * 1000).roundToInt()} ms" else "%.1f s".format(v)
    val T = 50.dp
    Facade("POLYSYNTHÉ ANALOGIQUE", Color(0xFFECE9E3), encre) {
        SectionVA("OSCILLATEURS", encre) {
            PotardV("FORME 1", s[Synthe.A_FORME1], 0f..2f, 1f, T, gris, encre, formes[s[Synthe.A_FORME1].roundToInt().coerceIn(0, 2)], Modifier.weight(1f), entier = true) { regler(Synthe.A_FORME1, it) }
            PotardV("LARGEUR", s[Synthe.A_PW], 0f..1f, 0f, T, gris, encre, pc(s[Synthe.A_PW]), Modifier.weight(1f)) { regler(Synthe.A_PW, it) }
            PotardV("FORME 2", s[Synthe.A_FORME2], 0f..2f, 1f, T, gris, encre, formes[s[Synthe.A_FORME2].roundToInt().coerceIn(0, 2)], Modifier.weight(1f), entier = true) { regler(Synthe.A_FORME2, it) }
            PotardV("OCTAVE 2", s[Synthe.A_OCT2], -24f..24f, 0f, T, gris, encre, "%+d dt".format(s[Synthe.A_OCT2].roundToInt()), Modifier.weight(1f), entier = true) { regler(Synthe.A_OCT2, it) }
        }
        SectionVA("MÉLANGE", encre) {
            PotardV("DÉSACC.", s[Synthe.A_DESACC], 0f..1f, 0.55f, T, gris, encre, "%+d ct".format(((s[Synthe.A_DESACC] - 0.5f) * 100).roundToInt()), Modifier.weight(1f)) { regler(Synthe.A_DESACC, it) }
            PotardV("OSC 1 / 2", s[Synthe.A_MIX], 0f..1f, 0.5f, T, gris, encre, pc(s[Synthe.A_MIX]), Modifier.weight(1f)) { regler(Synthe.A_MIX, it) }
            PotardV("SUB", s[Synthe.A_SUB], 0f..1f, 0f, T, gris, encre, pc(s[Synthe.A_SUB]), Modifier.weight(1f)) { regler(Synthe.A_SUB, it) }
            PotardV("BRUIT", s[Synthe.A_BRUIT], 0f..1f, 0f, T, gris, encre, pc(s[Synthe.A_BRUIT]), Modifier.weight(1f)) { regler(Synthe.A_BRUIT, it) }
        }
        SectionVA("FILTRE 24 dB", encre) {
            val fc = 20.0 * Math.pow(2.0, 10.0 * s[Synthe.A_CUTOFF])
            PotardV("COUPURE", s[Synthe.A_CUTOFF], 0f..1f, 0.55f, 64.dp, orange, encre, if (fc >= 1000) "%.1f kHz".format(fc / 1000) else "${fc.roundToInt()} Hz", Modifier.weight(1.3f)) { regler(Synthe.A_CUTOFF, it) }
            PotardV("RÉSO.", s[Synthe.A_RESO], 0f..1f, 0.2f, 64.dp, orange, encre, pc(s[Synthe.A_RESO]), Modifier.weight(1.3f)) { regler(Synthe.A_RESO, it) }
            PotardV("ENV", s[Synthe.A_ENVF], 0f..1f, 0.7f, T, orange, encre, "%+d %%".format(((s[Synthe.A_ENVF] - 0.5f) * 200).roundToInt()), Modifier.weight(1f)) { regler(Synthe.A_ENVF, it) }
            PotardV("CLAVIER", s[Synthe.A_KBD], 0f..1f, 0.5f, T, orange, encre, pc(s[Synthe.A_KBD]), Modifier.weight(1f)) { regler(Synthe.A_KBD, it) }
            PotardV("DRIVE", s[Synthe.A_DRIVE], 0f..1f, 0.2f, T, orange, encre, pc(s[Synthe.A_DRIVE]), Modifier.weight(1f)) { regler(Synthe.A_DRIVE, it) }
        }
        SectionVA("ENVELOPPE DU FILTRE", encre) {
            PotardV("A", s[Synthe.A_FATT], 0.001f..5f, 0.005f, T, orange, encre, sec(s[Synthe.A_FATT]), Modifier.weight(1f)) { regler(Synthe.A_FATT, it) }
            PotardV("D", s[Synthe.A_FDEC], 0.01f..5f, 0.4f, T, orange, encre, sec(s[Synthe.A_FDEC]), Modifier.weight(1f)) { regler(Synthe.A_FDEC, it) }
            PotardV("S", s[Synthe.A_FSUS], 0f..1f, 0.3f, T, orange, encre, pc(s[Synthe.A_FSUS]), Modifier.weight(1f)) { regler(Synthe.A_FSUS, it) }
            PotardV("R", s[Synthe.A_FREL], 0.01f..5f, 0.4f, T, orange, encre, sec(s[Synthe.A_FREL]), Modifier.weight(1f)) { regler(Synthe.A_FREL, it) }
        }
        SectionVA("ENVELOPPE DU VOLUME", encre) {
            PotardV("A", s[Synthe.ATT], 0.001f..5f, 0.01f, T, bleu, encre, sec(s[Synthe.ATT]), Modifier.weight(1f)) { regler(Synthe.ATT, it) }
            PotardV("D", s[Synthe.DEC], 0.01f..5f, 0.3f, T, bleu, encre, sec(s[Synthe.DEC]), Modifier.weight(1f)) { regler(Synthe.DEC, it) }
            PotardV("S", s[Synthe.SUS], 0f..1f, 0.8f, T, bleu, encre, pc(s[Synthe.SUS]), Modifier.weight(1f)) { regler(Synthe.SUS, it) }
            PotardV("R", s[Synthe.REL], 0.01f..5f, 0.4f, T, bleu, encre, sec(s[Synthe.REL]), Modifier.weight(1f)) { regler(Synthe.REL, it) }
        }
        SectionVA("LFO", encre) {
            PotardV("VITESSE", s[Synthe.A_LFO_VIT], 0.05f..20f, 4f, T, gris, encre, "%.2f Hz".format(s[Synthe.A_LFO_VIT]), Modifier.weight(1f)) { regler(Synthe.A_LFO_VIT, it) }
            PotardV("→ HAUTEUR", s[Synthe.A_LFO_HAUT], 0f..1f, 0f, T, gris, encre, pc(s[Synthe.A_LFO_HAUT]), Modifier.weight(1f)) { regler(Synthe.A_LFO_HAUT, it) }
            PotardV("→ FILTRE", s[Synthe.A_LFO_FILT], 0f..1f, 0f, T, gris, encre, pc(s[Synthe.A_LFO_FILT]), Modifier.weight(1f)) { regler(Synthe.A_LFO_FILT, it) }
            PotardV("→ LARGEUR", s[Synthe.A_LFO_PWM], 0f..1f, 0f, T, gris, encre, pc(s[Synthe.A_LFO_PWM]), Modifier.weight(1f)) { regler(Synthe.A_LFO_PWM, it) }
        }
        SectionVA("JEU", encre) {
            PotardV("UNISSON", s[Synthe.A_UNI], 0f..1f, 0f, T, bleu, encre, pc(s[Synthe.A_UNI]), Modifier.weight(1f)) { regler(Synthe.A_UNI, it) }
            PotardV("CHORUS", s[Synthe.A_CHORUS], 0f..1f, 0.3f, T, bleu, encre, pc(s[Synthe.A_CHORUS]), Modifier.weight(1f)) { regler(Synthe.A_CHORUS, it) }
            PotardV("GLIDE", s[Synthe.GLISSE], 0f..1f, 0f, T, bleu, encre, sec(s[Synthe.GLISSE] * 0.5f), Modifier.weight(1f)) { regler(Synthe.GLISSE, it) }
            PotardV("VÉL→FILT.", s[Synthe.VEL_TIMBRE], 0f..1f, 0.3f, T, bleu, encre, pc(s[Synthe.VEL_TIMBRE]), Modifier.weight(1f)) { regler(Synthe.VEL_TIMBRE, it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Choix("Poly", s[Synthe.MONO] < 0.5f, Modifier.weight(1f), taille = 12) { regler(Synthe.MONO, 0f) }
            Choix("Mono", s[Synthe.MONO] >= 0.5f, Modifier.weight(1f), taille = 12) { regler(Synthe.MONO, 1f) }
            PotardV("TRANSPO", s[Synthe.TRANSPO], -24f..24f, 0f, 44.dp, gris, encre, "%+d".format(s[Synthe.TRANSPO].roundToInt()), Modifier.weight(1f), entier = true) { regler(Synthe.TRANSPO, it) }
            PotardV("VOLUME", s[Synthe.VOLUME], 0f..1f, 0.8f, 44.dp, gris, encre, pc(s[Synthe.VOLUME]), Modifier.weight(1f)) { regler(Synthe.VOLUME, it) }
        }
    }
}

@Composable
internal fun PageSynth(projet: Projet, etat: EtatUi) {
    val t = projet.trackActive
    val tr = projet.tracks[t]
    if (tr.type != 1) { Aide("Cette page sert aux tracks keygroup. Crée une track « + Keygroup » depuis la page principale."); return }
    var grille by remember { mutableStateOf(false) }
    fun regler(k: Int, v: Float) {
        tr.synth[k] = v
        projet.appliquerSynth(t)
        Mod.apprendre(projet, Cible(4, t, k))
    }
    val s = tr.synth
    val src = s[Synthe.SOURCE].roundToInt()
    Titre("Moteur de son")
    for (ligne in listOf(listOf(Synthe.SRC_PLAITS, Synthe.SRC_VA, Synthe.SRC_303), listOf(Synthe.SRC_RINGS, Synthe.SRC_SAMPLE))) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (k in ligne) {
            Choix(Synthe.SOURCES[k], src == k, Modifier.weight(1f), taille = 13) {
                if (k != src) {
                    Synthe.preReglages(k).forEach { (i, v) -> tr.synth[i] = v }
                    tr.synth[Synthe.SOURCE] = k.toFloat()
                    projet.appliquerSynth(t)
                }
            }
        }
        if (ligne.size == 2) Spacer(Modifier.weight(1f))
    }
    if (src == Synthe.SRC_SAMPLE) {
        Aide("La track joue le son du pad A1 en gamme sur les pads. Charge-le et règle-le dans Pad Edit (bouton ci-dessous).")
        Bouton("Ouvrir Pad Edit (pad A1)", Modifier.fillMaxWidth()) { etat.padLocal = 0; etat.banque = 0; etat.page = Page.PAD_EDIT }
        return
    }
    if (src == Synthe.SRC_303) {
        FacadeAcid(s) { k, v -> regler(k, v) }
        Aide("Glisse un bouton vers le haut ou la droite pour le tourner, double-touche pour revenir au réglage de départ. Accent : frappe forte (vélocité 100 sur 127 ou plus). Slide : une note jouée en tenant la précédente, ou deux notes qui se chevauchent en séquence.")
        Bouton("Jouer aux pads", Modifier.fillMaxWidth().height(54.dp), couleur = Couleurs.RougeSombre) { etat.page = Page.PADS }
        return
    }
    if (src == Synthe.SRC_VA) {
        FacadeAnalogique(s) { k, v -> regler(k, v) }
        Aide("Deux oscillateurs, un sub et du bruit passent dans un filtre 24 dB résonant, avec son enveloppe, puis l'enveloppe de volume. Glisse un bouton vers le haut ou la droite pour le tourner, double-touche pour le réglage de départ.")
        Bouton("Jouer aux pads", Modifier.fillMaxWidth().height(46.dp), couleur = Couleurs.RougeSombre) { etat.page = Page.PADS }
        return
    }
    if (src == Synthe.SRC_RINGS) {
        FacadeRings(s) { k, v -> regler(k, v) }
        Aide("Chaque note pince le résonateur. POLYPHONIE et M (modèle) se changent en touchant les poussoirs. Double-touche un bouton pour revenir au réglage de départ.")
        Bouton("Jouer aux pads", Modifier.fillMaxWidth().height(54.dp), couleur = Couleurs.RougeSombre) { etat.page = Page.PADS }
        return
    }
    FacadePlaits(s) { k, v -> regler(k, v) }
    Titre("Enveloppe")
    val adsr = s[Synthe.MODE_ENV] >= 0.5f
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choix("ADSR (notes tenues)", adsr, Modifier.weight(1.2f), taille = 13) { regler(Synthe.MODE_ENV, 1f) }
        Choix("LPG (percussif)", !adsr, Modifier.weight(1f), taille = 13) { regler(Synthe.MODE_ENV, 0f) }
    }
    if (adsr) {
        Reglage("Attaque", s[Synthe.ATT], 0.001f..3f, "%.3f s".format(s[Synthe.ATT]), 0.005f) { regler(Synthe.ATT, it) }
        Reglage("Déclin", s[Synthe.DEC], 0.01f..3f, "%.2f s".format(s[Synthe.DEC]), 0.3f) { regler(Synthe.DEC, it) }
        Reglage("Maintien", s[Synthe.SUS], 0f..1f, pourcent(s[Synthe.SUS]), 0.7f) { regler(Synthe.SUS, it) }
        Reglage("Relâchement", s[Synthe.REL], 0.005f..5f, "%.2f s".format(s[Synthe.REL]), 0.3f) { regler(Synthe.REL, it) }
    } else {
        Reglage("Déclin", s[Synthe.DECLIN], 0f..1f, pourcent(s[Synthe.DECLIN]), 0.5f) { regler(Synthe.DECLIN, it) }
        Reglage("Couleur du LPG", s[Synthe.COULEUR], 0f..1f, pourcent(s[Synthe.COULEUR]), 0.5f) { regler(Synthe.COULEUR, it) }
        Aide("Le LPG de Plaits : chaque note frappe un filtre-ampli qui retombe tout seul (déclin). La couleur va d'un simple VCA à un filtre qui s'assombrit.")
    }
    Titre("Jeu")
    Reglage("Volume", s[Synthe.VOLUME], 0f..1f, pourcent(s[Synthe.VOLUME]), 0.8f) { regler(Synthe.VOLUME, it) }
    Reglage("Transposition", s[Synthe.TRANSPO], -24f..24f, "%+d dt".format(s[Synthe.TRANSPO].roundToInt()), 0f, entier = true) { regler(Synthe.TRANSPO, it) }
    Reglage("Vélocité → timbre", s[Synthe.VEL_TIMBRE], 0f..1f, pourcent(s[Synthe.VEL_TIMBRE]), 0.3f) { regler(Synthe.VEL_TIMBRE, it) }
    Reglage("Sortie OUT ↔ AUX", s[Synthe.AUX], 0f..1f, if (s[Synthe.AUX] < 0.02f) "OUT" else if (s[Synthe.AUX] > 0.98f) "AUX" else pourcent(s[Synthe.AUX]), 0f) { regler(Synthe.AUX, it) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choix("Poly (8 voix)", s[Synthe.MONO] < 0.5f, Modifier.weight(1f), taille = 13) { regler(Synthe.MONO, 0f) }
        Choix("Mono", s[Synthe.MONO] >= 0.5f, Modifier.weight(1f), taille = 13) { regler(Synthe.MONO, 1f) }
    }
    Aide("AUX est la deuxième sortie de Plaits : une variante du son (sous-oscillateur, autre forme d'onde, bruit…). Les inserts, le Mixer et la page Mod (cible « Synth ») s'appliquent à cette track comme aux autres.")
    Bouton("Jouer aux pads", Modifier.fillMaxWidth().height(54.dp), couleur = Couleurs.RougeSombre) { etat.page = Page.PADS }
}
