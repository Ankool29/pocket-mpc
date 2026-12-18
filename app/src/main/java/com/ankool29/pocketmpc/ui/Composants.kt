package com.ankool29.pocketmpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Thème clair et épuré : fond gris très clair, panneaux blancs, un seul accent orange doux. */
object Couleurs {
    val Fond = Color(0xFFF4F4F2)
    val Panneau = Color(0xFFFFFFFF)
    val Bord = Color(0xFFE2E2DE)
    val Pad = Color(0xFFFFFFFF)
    val PadVide = Color(0xFFECECE8)
    val Accent = Color(0xFFF28C38)
    val AccentClair = Color(0xFFFCE6D2) // remplissage des curseurs, sélections douces
    val Rouge = Accent // sélection, élément actif
    val RougeSombre = Accent // boutons d'action importants
    val Rec = Color(0xFFE5484D) // enregistrement et crêtes seulement
    val Entete = Color(0xFFFFFFFF)
    val Vert = Color(0xFF2E9E5B)
    val Cyan = Color(0xFFD9731F) // valeurs (orange plus soutenu, lisible sur blanc)
    val Jaune = Color(0xFFC99A06) // repères, édition en cours
    val Texte = Color(0xFF1C1C1E)
    val Texte2 = Color(0xFF7A7A80) // étiquettes
    val Onde = Color(0xFF4A4A50) // formes d'onde
    val Ecran = Color(0xFFEFEFEC) // fonds des écrans (formes d'onde, mini-écrans)
    val Voile = Color(0xB3F4F4F2) // partie grisée hors sélection
}

/** Texte lisible sur une couleur de fond (blanc sur l'accent, foncé sur les fonds clairs). */
fun texteSur(fond: Color): Color = if (fond.luminance() < 0.6f) Color.White else Couleurs.Texte

private val Forme = RoundedCornerShape(8.dp)

/** Bouton à bascule, grand et lisible. */
@Composable
fun Choix(
    texte: String,
    actif: Boolean,
    modifier: Modifier = Modifier,
    couleur: Color = Couleurs.Rouge,
    active: Boolean = true,
    taille: Int = 14,
    onClick: () -> Unit,
) {
    Box(
        modifier.heightIn(min = 38.dp).clip(Forme)
            .background(if (actif) couleur else Couleurs.Pad)
            .border(1.dp, if (actif) couleur else Couleurs.Bord, Forme)
            .clickable(enabled = active) { onClick() }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            texte, fontSize = taille.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis,
            color = if (!active) Couleurs.Texte2.copy(alpha = 0.4f) else if (actif) texteSur(couleur) else Couleurs.Texte,
        )
    }
}

/** Bouton d'action simple. */
@Composable
fun Bouton(texte: String, modifier: Modifier = Modifier, couleur: Color = Couleurs.Pad, active: Boolean = true, taille: Int = 14, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 38.dp).clip(Forme).background(if (active) couleur else Couleurs.PadVide)
            .border(1.dp, Couleurs.Bord, Forme).clickable(enabled = active) { onClick() }.padding(horizontal = if (taille < 14) 4.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texte, fontSize = taille.sp, fontWeight = FontWeight.Bold, maxLines = 1, color = if (active) texteSur(couleur) else Couleurs.Texte2.copy(alpha = 0.4f))
    }
}

/**
 * Réglage en barre épaisse : glisser le doigt à gauche ou à droite n'importe où sur la barre
 * (toute la largeur = toute la plage), double-tape pour revenir à la valeur par défaut.
 */
@Composable
fun Reglage(
    titre: String,
    valeur: Float,
    plage: ClosedFloatingPointRange<Float>,
    texte: String,
    defaut: Float,
    entier: Boolean = false,
    onChange: (Float) -> Unit,
) {
    val actuelle by rememberUpdatedState(valeur)
    val changer by rememberUpdatedState(onChange)
    val etendue = plage.endInclusive - plage.start
    val frac = ((valeur - plage.start) / etendue).coerceIn(0f, 1f)
    Box(
        Modifier.fillMaxWidth().height(42.dp).clip(Forme).background(Couleurs.Pad).border(1.dp, Couleurs.Bord, Forme)
            .pointerInput(plage) {
                var brut = 0f
                detectHorizontalDragGestures(
                    onDragStart = { brut = actuelle },
                    onHorizontalDrag = { c, d ->
                        c.consume()
                        brut = (brut + d / size.width * etendue).coerceIn(plage.start, plage.endInclusive)
                        changer(if (entier) brut.roundToInt().toFloat() else brut)
                    },
                )
            }
            .pointerInput(defaut) { detectTapGestures(onDoubleTap = { changer(defaut) }) },
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(Couleurs.AccentClair))
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(titre.uppercase(), color = Couleurs.Texte2, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(texte, color = Couleurs.Cyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Petit titre de section. */
@Composable
fun Titre(t: String) = Text(t.uppercase(), color = Couleurs.Texte2, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)

/** Onglets en bas de l'écran, comme sur la MPC : l'onglet actif est souligné de rouge. */
@Composable
fun Onglets(noms: List<String>, choisi: Int, onClick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(Forme).background(Couleurs.Panneau).border(1.dp, Couleurs.Bord, Forme)) {
        noms.forEachIndexed { i, nom ->
            Box(
                Modifier.weight(1f).height(40.dp).clickable { onClick(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(nom.uppercase(), color = if (i == choisi) Couleurs.Texte else Couleurs.Texte2, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                if (i == choisi) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.8f).height(3.dp).background(Couleurs.Rouge))
            }
        }
    }
}

/** Texte d'aide. */
@Composable
fun Aide(t: String) = Text(t, color = Couleurs.Texte2, fontSize = 13.sp)

/** Ligne de boutons qui défile si elle est trop longue. */
@Composable
fun Ligne(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
