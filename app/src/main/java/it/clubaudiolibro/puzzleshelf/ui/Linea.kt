package it.clubaudiolibro.puzzleshelf.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.clubaudiolibro.puzzleshelf.R
import it.clubaudiolibro.puzzleshelf.core.Game

/** Lo stile "Linea": bianco, nero e un colore per ogni gioco. Colori e caratteri stanno tutti qui. */
object Linea {
    val paper = Color.White
    val ink = Color(0xFF111111)
    val muted = Color(0xFF5E5E5E)
    val faint = Color(0xFFC4C4C4)
    val track = Color(0xFFDCDCDC)
    val given = Color(0xFFEDEDED)
    val accent = Color(0xFFD9360B)
    val margin = 22.dp

    val sun = Color(0xFFF0A000)
    val moon = Color(0xFF3558B8)

    /** I colori dei settori di Regine (i primi nove) e dei rettangoli (tutti): chiari, così il nero ci si legge sopra. */
    val areas = listOf(
        Color(0xFFC4A8EC), Color(0xFFFFC078), Color(0xFF8FBEFF), Color(0xFFA9DC8E), Color(0xFFFF8F78), Color(0xFFF3E45E),
        Color(0xFFF3AED2), Color(0xFF7DD8D0), Color(0xFFCFC8B8), Color(0xFFCB9A6B), Color(0xFFB9C74A), Color(0xFFA7B6C8),
    )
}

/** Il colore del gioco: nome, puzzle completati, pulsanti e mosse. */
val Game.color: Color get() = when (this) {
    Game.REGINE -> Color(0xFF7B3FC4)
    Game.SOLE_LUNA -> Color(0xFFAD5F00)
    Game.PERCORSO -> Color(0xFFD9360B)
    Game.SUDOKU -> Color(0xFF1B7F4B)
    Game.RETTANGOLI -> Color(0xFF1668C7)
    Game.PONTI -> Color(0xFFC2257A)
}

/** Lo stesso colore, molto chiaro, per i fondi. */
val Game.tint: Color get() = lerp(Color.White, color, .16f)

val Archivo = FontFamily(
    Font(R.font.archivo_regular, FontWeight.Normal),
    Font(R.font.archivo_semibold, FontWeight.SemiBold),
    Font(R.font.archivo_extrabold, FontWeight.ExtraBold),
)
val Regular = FontWeight.Normal
val Semi = FontWeight.SemiBold
val Extra = FontWeight.ExtraBold

@Composable
fun LineaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Linea.accent, onPrimary = Linea.paper, background = Linea.paper, onBackground = Linea.ink,
            surface = Linea.paper, onSurface = Linea.ink, outline = Linea.muted,
        ),
        content = content,
    )
}

@Composable
fun Label(
    text: String, size: Int, modifier: Modifier = Modifier, weight: FontWeight = Regular, color: Color = Linea.ink,
    line: Int = size * 13 / 10, align: TextAlign? = null, maxLines: Int = Int.MAX_VALUE,
) = Text(
    text, modifier, textAlign = align, maxLines = maxLines,
    style = TextStyle(fontFamily = Archivo, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, color = color, fontFeatureSettings = "tnum"),
)

object Icons {
    private fun icon(path: String) = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(addPathNodes(path), stroke = SolidColor(Linea.ink), strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        .build()
    val back = icon("M15 5L8 12L15 19")
    val undo = icon("M9 6L4 11L9 16M4 11H14A6 6 0 0 1 14 20H11")
    val hint = icon("M9 18H15M10 21H14M12 3A6 6 0 0 0 8.5 14C9 14.6 9 15 9 15.5H15C15 15 15 14.6 15.5 14A6 6 0 0 0 12 3Z")
    val help = icon("M12 3A9 9 0 1 0 12 21A9 9 0 1 0 12 3ZM9.4 9.6A2.7 2.7 0 1 1 12 12.6V13.6M12 17V17.1")
    val again = icon("M5 12A7 7 0 1 0 8 6.3M8 2.5V6.5H12")
}

/** Una riga nera sopra, spessa se [on]: segna le schede e i pulsanti. */
fun Modifier.topLine(on: Boolean, color: Color = if (on) Linea.ink else Linea.faint, width: Dp = if (on) 6.dp else 1.dp) =
    drawBehind { drawRect(color, size = Size(size.width, width.toPx())) }

@Composable
fun Bar(fraction: Float, modifier: Modifier = Modifier, color: Color = Linea.ink, track: Color = Linea.track) =
    Canvas(modifier.fillMaxWidth()) {
        drawRect(track)
        drawRect(color, Offset.Zero, Size(size.width * fraction.coerceIn(0f, 1f), size.height))
    }

@Composable
fun MainButton(text: String, color: Color = Linea.accent, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Box(modifier.fillMaxWidth().height(56.dp).background(color).clickable(role = Role.Button, onClick = onClick), Alignment.Center) {
        Label(text, 19, weight = Extra, color = Linea.paper)
    }

@Composable
fun PlainButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Box(
        modifier.fillMaxWidth().heightIn(min = 50.dp).border(2.dp, if (enabled) Linea.ink else Linea.faint)
            .clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        Alignment.Center,
    ) { Label(text, 16, weight = Semi, color = if (enabled) Linea.ink else Linea.muted, align = TextAlign.Center) }

@Composable
fun TopBar(title: String, right: String = "", color: Color = Linea.ink, onHelp: (() -> Unit)? = null, onBack: () -> Unit) =
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.offset(x = (-12).dp).size(48.dp).clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Indietro" },
            Alignment.Center,
        ) { Icon(Icons.back, null, tint = Linea.ink) }
        Label(title, 24, Modifier.weight(1f), Extra, color, maxLines = 1)
        if (right.isNotEmpty()) Label(right, 18, weight = Semi)
        if (onHelp != null) Box(
            Modifier.offset(x = 12.dp).size(48.dp).clickable(role = Role.Button, onClick = onHelp).semantics { contentDescription = "Come si gioca" },
            Alignment.Center,
        ) { Icon(Icons.help, null, tint = color) }
    }

@Composable
fun Figure(value: String, caption: String, modifier: Modifier = Modifier, color: Color = Linea.ink, size: Int = 28) =
    Column(modifier) {
        Label(value, size, weight = Extra, color = color, maxLines = 1)
        Label(caption, 14, color = Linea.muted)
    }
