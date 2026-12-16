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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Couleurs de l'écran de la MPC (OS 3) : anthracite, en-têtes cramoisis, valeurs turquoise, accents rouges. */
object Couleurs {
    val Fond = Color(0xFF1A1A1D)
    val Panneau = Color(0xFF262629)
    val Bord = Color(0xFF34343A)
    val Pad = Color(0xFF3A3A40)
    val PadVide = Color(0xFF2A2A2F)
    val Rouge = Color(0xFFE0243F)
    val RougeSombre = Color(0xFF7E1430)
    val Entete = Color(0xFFA3153A) // barre d'en-tête cramoisie
    val Vert = Color(0xFF2FBF71)
    val Cyan = Color(0xFF3FD4CC) // valeurs
    val Jaune = Color(0xFFE6D84A) // forme d'onde du Main Mode
    val Texte = Color(0xFFF2F2F4)
    val Texte2 = Color(0xFFABABB4) // étiquettes, lisibles sur l'anthracite
    val Onde = Color(0xFF3FD4CC)
}

private val Forme = RoundedCornerShape(10.dp)

/** Bouton à bascule, grand et lisible. */
@Composable
fun Choix(
    texte: String,
    actif: Boolean,
    modifier: Modifier = Modifier,
    couleur: Color = Couleurs.Rouge,
    active: Boolean = true,
    taille: Int = 15,
    onClick: () -> Unit,
) {
    Box(
        modifier.heightIn(min = 46.dp).clip(Forme)
            .background(if (actif) couleur else Couleurs.Pad)
            .border(1.dp, if (actif) couleur else Couleurs.Bord, Forme)
            .clickable(enabled = active) { onClick() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            texte, fontSize = taille.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis,
            color = if (!active) Couleurs.Texte2.copy(alpha = 0.4f) else Couleurs.Texte,
        )
    }
}

/** Bouton d'action simple. */
@Composable
fun Bouton(texte: String, modifier: Modifier = Modifier, couleur: Color = Couleurs.Pad, active: Boolean = true, taille: Int = 15, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 46.dp).clip(Forme).background(if (active) couleur else Couleurs.PadVide)
            .border(1.dp, Couleurs.Bord, Forme).clickable(enabled = active) { onClick() }.padding(horizontal = if (taille < 15) 4.dp else 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texte, fontSize = taille.sp, fontWeight = FontWeight.Bold, maxLines = 1, color = if (active) Couleurs.Texte else Couleurs.Texte2.copy(alpha = 0.4f))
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
        Modifier.fillMaxWidth().height(54.dp).clip(Forme).background(Couleurs.Pad).border(1.dp, Couleurs.Bord, Forme)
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
        Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(Couleurs.RougeSombre))
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(titre.uppercase(), color = Couleurs.Texte2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(texte, color = Couleurs.Cyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Petit titre de section. */
@Composable
fun Titre(t: String) = Text(t.uppercase(), color = Couleurs.Texte2, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)

/** Onglets en bas de l'écran, comme sur la MPC : l'onglet actif est souligné de rouge. */
@Composable
fun Onglets(noms: List<String>, choisi: Int, onClick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(Forme).background(Color.Black)) {
        noms.forEachIndexed { i, nom ->
            Box(
                Modifier.weight(1f).height(50.dp).clickable { onClick(i) },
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
fun Aide(t: String) = Text(t, color = Couleurs.Texte2, fontSize = 14.sp)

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
