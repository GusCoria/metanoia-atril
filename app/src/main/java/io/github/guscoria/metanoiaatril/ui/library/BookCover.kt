package io.github.guscoria.metanoiaatril.ui.library

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.db.BookEntity
import io.github.guscoria.metanoiaatril.ui.theme.Newsreader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Esquinas de un libro encuadernado: casi rectas en el lomo y redondeadas en el corte. */
internal val COVER_SHAPE = RoundedCornerShape(topStart = 2.dp, topEnd = 6.dp, bottomEnd = 6.dp, bottomStart = 2.dp)

/** Telas de los libros sin portada (docs/diseno/atril-aves.html). */
private val CLOTHS = listOf(0xFF7B4B2A, 0xFF35524A, 0xFF5A3E5C, 0xFF41597A, 0xFF5E5A50, 0xFF8A5A44).map(::Color)
private val GOLD = Color(0x99E6CF94)
private val CLOTH_TEXT = Color(0xFFF8F1E2)
private val PAGE_EDGE = Color(0xFFEDE6D4)

/** Imagen de portada guardada por la app (de un libro o de una colección), con lomo; mientras carga, un fondo liso. */
@Composable
internal fun CoverImage(path: String, description: String?, modifier: Modifier) {
    val cover by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path)?.asImageBitmap() }
    }
    val bound = modifier.shadow(3.dp, COVER_SHAPE).clip(COVER_SHAPE)
    val image = cover
    if (image == null) {
        Box(bound.background(MaterialTheme.colorScheme.surfaceVariant))
    } else {
        Image(
            image,
            description,
            bound.drawWithContent {
                drawContent()
                drawSpine(strength = 0.6f)
            },
            contentScale = ContentScale.Crop,
        )
    }
}

/**
 * Portada del EPUB con lomo. Sin portada no se inventa una ilustración (RF-IMP-003): tela lisa, siempre la misma para
 * cada libro, con su título si [large].
 */
@Composable
internal fun Cover(book: BookEntity, modifier: Modifier, large: Boolean = false) {
    val path = book.coverPath
    if (path != null) {
        CoverImage(path, stringResource(R.string.library_cover_description, book.title), modifier)
        return
    }
    ClothCover(book.contentHash, book.title, modifier, large)
}

/** Tela lisa, siempre la misma para cada [key], con [title] si [large]. También para una colección sin libros. */
@Composable
internal fun ClothCover(key: String, title: String, modifier: Modifier, large: Boolean) {
    val bound = modifier.shadow(3.dp, COVER_SHAPE).clip(COVER_SHAPE)
    Box(
        bound.background(CLOTHS[key.hashCode().mod(CLOTHS.size)]).drawWithContent {
            drawWeave()
            drawSpine(strength = 1f)
            if (large) drawFillet()
            drawContent()
        },
    ) {
        if (large) {
            Text(
                title,
                // El título ya se lee debajo.
                Modifier.padding(start = 17.dp, top = 11.dp, end = 10.dp, bottom = 32.dp).clearAndSetSemantics {},
                color = CLOTH_TEXT,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = Newsreader),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Sombra del lomo a la izquierda y canto de las páginas a la derecha. */
private fun DrawScope.drawSpine(strength: Float) {
    val width = 9.dp.toPx()
    drawRect(
        Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.4f * strength),
            0.33f to Color.Black.copy(alpha = 0.4f * strength),
            0.55f to Color.White.copy(alpha = 0.2f * strength),
            0.78f to Color.Black.copy(alpha = 0.2f * strength),
            1f to Color.Transparent,
            endX = width,
        ),
        size = Size(width, size.height),
    )
    val edge = 1.dp.toPx()
    drawRect(PAGE_EDGE, topLeft = Offset(size.width - edge, 0f), size = Size(edge, size.height))
}

private fun DrawScope.drawWeave() {
    val step = 3.dp.toPx()
    val thread = 1.dp.toPx()
    var y = 0f
    while (y < size.height) {
        drawRect(Color.White.copy(alpha = 0.05f), topLeft = Offset(0f, y), size = Size(size.width, thread))
        y += step
    }
    var x = 0f
    while (x < size.width) {
        drawRect(Color.Black.copy(alpha = 0.08f), topLeft = Offset(x, 0f), size = Size(thread, size.height))
        x += step
    }
}

private fun DrawScope.drawFillet() {
    val inset = 5.dp.toPx()
    val start = 11.dp.toPx()
    drawRect(GOLD, Offset(start, inset), Size(size.width - start - inset, size.height - 2 * inset), style = Stroke(1.dp.toPx()))
}
