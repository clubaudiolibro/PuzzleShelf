package it.clubaudiolibro.puzzleshelf.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.puzzleshelf.core.*
import it.clubaudiolibro.puzzleshelf.data.Store
import java.io.IOException
import java.time.LocalDate

/** Le immagini da comporre: ogni achievement dà un pezzo, e di ognuno si legge sempre come ottenerlo. */
@Composable
fun GalleryScreen(store: Store, start: Picture?, onBack: (() -> Unit)?) {
    val progress = store.progress
    val today = LocalDate.now()
    val gallery = remember(progress, today) { Gallery(progress, today) }
    var picture by rememberSaveable { mutableStateOf(start ?: gallery.current) }
    var selected by rememberSaveable(picture) { mutableStateOf<String?>(null) }

    // i pezzi che stanno scendendo al loro posto
    var landing by remember(picture) { mutableStateOf(emptySet<String>()) }
    val fall = remember(picture) { Animatable(1f) }
    LaunchedEffect(landing) {
        if (landing.isNotEmpty()) {
            fall.snapTo(0f)
            fall.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
            landing = emptySet()
        }
    }
    // lambda e non funzioni locali: il riferimento a una funzione locale resterebbe legato all'immagine di prima
    val place = { all: List<Achievement> ->
        val keys = all.map { it.key }.toSet()
        landing = keys
        selected = all.singleOrNull()?.key
        store.update { it.copy(placed = it.placed + keys) }
        store.save()
    }
    val touch = { a: Achievement ->
        if (gallery.piece(a) == Piece.DA_METTERE) place(listOf(a)) else selected = a.key
    }

    val waiting = gallery.waiting.filter { it in picture.achievements }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Linea.margin)) {
        val count = "${Picture.entries.sumOf(gallery::placed)} pezzi su ${Picture.all.size}"
        if (onBack != null) TopBar("Galleria", onBack = onBack)
        else Row(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Label("Galleria", 24, weight = Extra)
            Label(count, 15, weight = Semi, color = Linea.muted)
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            for (p in Picture.entries) {
                val on = p == picture
                Column(
                    Modifier.weight(1f).topLine(on).clickable(role = Role.Tab) { picture = p }.padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Label(p.title, 16, weight = Semi, color = if (on) Linea.ink else Linea.muted, maxLines = 1)
                    Label("${gallery.placed(p)} / ${p.achievements.size}", 14, color = if (gallery.waiting.any { it in p.achievements }) Linea.accent else Linea.muted)
                }
            }
        }
        Jigsaw(picture, gallery, selected, landing, { fall.value }, touch)
        Spacer(Modifier.height(14.dp))
        if (waiting.isNotEmpty()) {
            MainButton(if (waiting.size == 1) "Metti il pezzo" else "Metti ${if (waiting.size == 8 || waiting.size == 11) "gli" else "i"} ${waiting.size} pezzi") { place(waiting) }
            Spacer(Modifier.height(14.dp))
        }
        val chosen = picture.achievements.firstOrNull { it.key == selected }
        Box(Modifier.fillMaxWidth().heightIn(min = 76.dp).background(Linea.given).padding(14.dp), Alignment.CenterStart) {
            if (chosen != null) Goal(chosen, gallery)
            else Label(if (gallery.isComplete(picture)) "Immagine completata!" else "Tocca un pezzo mancante per vedere come si ottiene.", 16, line = 22)
        }
        Label("Tutti i pezzi", 18, Modifier.padding(top = 20.dp, bottom = 4.dp), Extra)
        for (a in picture.achievements) Box(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { touch(a) }.padding(vertical = 10.dp),
        ) { Goal(a, gallery) }
        Spacer(Modifier.height(16.dp))
    }
}

/** Cosa fare per un pezzo, e a che punto si è. */
@Composable
private fun Goal(a: Achievement, gallery: Gallery) = Column(Modifier.fillMaxWidth()) {
    val color = a.game?.color ?: Linea.ink
    val piece = gallery.piece(a)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        Label(a.text, 16, Modifier.weight(1f), line = 22)
        when (piece) {
            Piece.MANCANTE -> Label("${Format.count(gallery.value(a))} / ${Format.count(a.goal)}", 16, weight = Semi)
            Piece.DA_METTERE -> Label("Da mettere", 16, weight = Extra, color = Linea.accent)
            Piece.AL_SUO_POSTO -> Label("Fatto", 16, weight = Extra, color = color)
        }
    }
    Bar(gallery.value(a).toFloat() / a.goal, Modifier.padding(top = 6.dp).height(4.dp), color)
}

@Composable
private fun Jigsaw(
    picture: Picture, gallery: Gallery, selected: String?, landing: Set<String>, fall: () -> Float, onTouch: (Achievement) -> Unit,
) {
    val context = LocalContext.current
    val image = remember(picture) { load(context, picture) }
    val touch by rememberUpdatedState(onTouch)
    val n = picture.side
    val order = remember(picture) { List(n * n) { picture.at(it) } }
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "${picture.title}, ${gallery.placed(picture)} pezzi su ${n * n}" }
            .pointerInput(picture) {
                detectTapGestures { at ->
                    val column = (at.x * n / size.width).toInt().coerceIn(0, n - 1)
                    val row = (at.y * n / size.height).toInt().coerceIn(0, n - 1)
                    touch(order[row * n + column])
                }
            },
    ) {
        val cell = size.width / n
        val line = 1.5.dp.toPx()
        fun whole() = drawImage(image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium)
        if (gallery.isComplete(picture) && landing.isEmpty()) {
            whole()
        } else {
            val shapes = List(n * n) { piecePath(it % n, it / n, n, cell) }
            for (i in shapes.indices) {
                val piece = gallery.piece(order[i])
                if (piece == Piece.AL_SUO_POSTO && order[i].key !in landing) clipPath(shapes[i]) { whole() }
                else drawPath(shapes[i], if (piece == Piece.DA_METTERE) lerp(Color.White, Linea.accent, .22f) else Linea.given)
            }
            for (i in shapes.indices) drawPath(shapes[i], if (gallery.piece(order[i]) == Piece.AL_SUO_POSTO) Linea.ink else Color(0xFF9A9A9A), style = Stroke(line))
            for (i in shapes.indices) if (gallery.piece(order[i]) == Piece.DA_METTERE) {
                drawPath(shapes[i], Linea.accent, style = Stroke(line * 2))
                plus(center(i, n, cell), cell * .13f, line * 3)
            }
            for (i in shapes.indices) if (order[i].key in landing) {
                val t = fall()
                scale(1.5f - .5f * t, center(i, n, cell)) {
                    clipPath(shapes[i]) { whole() }
                    drawPath(shapes[i], Linea.ink, style = Stroke(line * 1.5f))
                }
            }
        }
        val chosen = order.indexOfFirst { it.key == selected }
        if (chosen >= 0 && !gallery.isComplete(picture)) drawPath(piecePath(chosen % n, chosen / n, n, cell), Linea.ink, style = Stroke(line * 2.5f))
        drawRect(Linea.ink, style = Stroke(3.dp.toPx()))
    }
}

private fun center(i: Int, n: Int, cell: Float) = Offset((i % n + .5f) * cell, (i / n + .5f) * cell)

private fun DrawScope.plus(at: Offset, r: Float, width: Float) {
    drawLine(Linea.accent, at - Offset(r, 0f), at + Offset(r, 0f), width, StrokeCap.Round)
    drawLine(Linea.accent, at - Offset(0f, r), at + Offset(0f, r), width, StrokeCap.Round)
}

/** Il segno dei pezzi nuovi, a fine puzzle. */
@Composable
fun PieceMark(modifier: Modifier) = Canvas(modifier) {
    val cell = size.width * .72f
    val path = Path().apply {
        moveTo(0f, size.height - cell)
        edge(Offset(0f, size.height - cell), Offset(cell, 0f), -1)
        edge(Offset(cell, size.height - cell), Offset(0f, cell), -1)
        lineTo(0f, size.height)
        close()
    }
    drawPath(path, Linea.accent)
}

/** La forma di un pezzo. Due vicini usano lo stesso lato, percorso al contrario, così combaciano. */
private fun piecePath(column: Int, row: Int, n: Int, cell: Float) = Path().apply {
    // da che parte sporge l'incastro: sempre uguale per lo stesso lato
    fun side(x: Int, y: Int, vertical: Boolean) = when {
        if (vertical) x == 0 || x == n else y == 0 || y == n -> 0
        (x * 5 + y * 3 + (if (vertical) 1 else 0) + x * y) % 2 == 0 -> 1
        else -> -1
    }
    val a = Offset(column * cell, row * cell)
    val right = Offset(cell, 0f)
    val down = Offset(0f, cell)
    moveTo(a.x, a.y)
    edge(a, right, side(column, row, false))
    edge(a + right, down, side(column + 1, row, true))
    edge(a + right + down, -right, -side(column, row + 1, false))
    edge(a + down, -down, -side(column, row, true))
    close()
}

/** Un lato da [from] lungo [along], con l'incastro dalla parte di [bump] (0 = dritto, sul bordo). */
private fun Path.edge(from: Offset, along: Offset, bump: Int) {
    val across = Offset(-along.y, along.x) * bump.toFloat()
    fun at(t: Float, h: Float) = from + along * t + across * h
    fun curve(a: Offset, b: Offset, c: Offset) = cubicTo(a.x, a.y, b.x, b.y, c.x, c.y)
    if (bump != 0) {
        at(.38f, 0f).let { lineTo(it.x, it.y) }
        curve(at(.46f, 0f), at(.43f, .06f), at(.40f, .09f))
        curve(at(.33f, .16f), at(.40f, .24f), at(.50f, .24f))
        curve(at(.60f, .24f), at(.67f, .16f), at(.60f, .09f))
        curve(at(.57f, .06f), at(.54f, 0f), at(.62f, 0f))
    }
    at(1f, 0f).let { lineTo(it.x, it.y) }
}

private fun load(context: Context, picture: Picture): ImageBitmap = try {
    context.assets.open("galleria/${picture.key}.webp").use { BitmapFactory.decodeStream(it) }.asImageBitmap()
} catch (_: IOException) {
    draft(picture)
}

/** Provvisoria: un mosaico con i colori dei giochi, finché l'immagine vera non c'è. */
private fun draft(picture: Picture): ImageBitmap = ImageBitmap(600, 600).also { image ->
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), Size(600f, 600f)) {
        for (i in 0 until 36) drawRect(Linea.areas[(i * 5 + i / 6 + picture.ordinal) % Linea.areas.size], Offset(i % 6 * 100f, i / 6 * 100f), Size(100f, 100f))
    }
}
