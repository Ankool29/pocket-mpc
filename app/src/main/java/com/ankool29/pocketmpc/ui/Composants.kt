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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Couleurs inspirées de la MPC One+ : noir, pads gris rétroéclairés, accents rouges. */
object Couleurs {
    val Fond = Color(0xFF0A0A0C)
    val Panneau = Color(0xFF17171B)
    val Bord = Color(0xFF2C2C33)
    val Pad = Color(0xFF34343B)
    val PadVide = Color(0xFF1E1E23)
    val Rouge = Color(0xFFE5303A)
    val RougeSombre = Color(0xFF6B1A20)
    val Vert = Color(0xFF2FBF71)
    val Texte = Color(0xFFF4F4F6)
    val Texte2 = Color(0xFFBDBDC7) // secondaire, mais lisible
    val Onde = Color(0xFF8FD3FF)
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
            texte, fontSize = taille.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center,
            color = if (!active) Couleurs.Texte2.copy(alpha = 0.4f) else Couleurs.Texte,
        )
    }
}

/** Bouton d'action simple. */
@Composable
fun Bouton(texte: String, modifier: Modifier = Modifier, couleur: Color = Couleurs.Pad, active: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 46.dp).clip(Forme).background(if (active) couleur else Couleurs.PadVide)
            .border(1.dp, Couleurs.Bord, Forme).clickable(enabled = active) { onClick() }.padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texte, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, color = if (active) Couleurs.Texte else Couleurs.Texte2.copy(alpha = 0.4f))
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
            Text(titre, color = Couleurs.Texte, fontSize = 15.sp)
            Spacer(Modifier.weight(1f))
            Text(texte, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Petit titre de section. */
@Composable
fun Titre(t: String) = Text(t.uppercase(), color = Couleurs.Rouge, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)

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
