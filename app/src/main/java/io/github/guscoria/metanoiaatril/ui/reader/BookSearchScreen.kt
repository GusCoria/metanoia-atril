package io.github.guscoria.metanoiaatril.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.ui.BirdMessage
import io.github.guscoria.metanoiaatril.ui.SearchBar
import io.github.guscoria.metanoiaatril.ui.theme.shrinkToFit
import io.github.guscoria.metanoiaatril.ui.theme.textScale

/**
 * Buscar en el libro (docs/14, etapa 1): el campo y, por capítulos, los resultados. [tocPages] son las páginas de [toc]
 * (ver [tocPages]) y [bookPages], las del libro.
 */
@Composable
internal fun BookSearchScreen(controls: SearchControls, toc: List<TocEntry>, tocPages: List<Int?>, bookPages: Int) {
    val search = controls.search
    var text by rememberSaveable { mutableStateOf(search?.query.orEmpty()) }
    var tooShort by rememberSaveable { mutableStateOf(false) }
    fun submit(wholeWord: Boolean) {
        val query = text.trim()
        tooShort = tooShortToSearch(query, wholeWord)
        if (!tooShort) controls.onSearch(query)
    }
    Scaffold(
        topBar = {
            SearchBar(
                text,
                stringResource(R.string.reader_search),
                onChange = {
                    text = it
                    tooShort = false
                },
                onClose = controls.onClose,
                onSearch = {
                    submit(controls.wholeWord)
                    !tooShort
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Box(Modifier.padding(horizontal = 24.dp)) {
                SettingSwitch(R.string.reader_search_whole_word, controls.wholeWord) { on ->
                    // Se repite lo que ya se había mandado buscar; lo que aún se escribe espera a la tecla.
                    val submitted = tooShort || search?.isFor(text, controls.wholeWord) == true
                    controls.onWholeWord(on)
                    if (submitted) submit(on)
                }
            }
            when {
                text.isBlank() -> SearchHelp(R.string.reader_search_help)
                tooShort -> SearchHelp(R.string.reader_search_too_short)
                search == null || !search.isFor(text, controls.wholeWord) -> SearchHelp(R.string.reader_search_press_key)
                search.hits.isEmpty() && !search.running && !search.failed -> BirdMessage(
                    R.drawable.ave_carpintero,
                    200.dp,
                    stringResource(R.string.library_search_empty, search.query),
                    stringResource(if (controls.wholeWord) R.string.reader_search_empty_whole_word else R.string.reader_search_empty_hint),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                else -> {
                    SearchStatus(search, bookPages)
                    SearchHits(search, toc, tocPages, onHit = { controls.onHit(it, true) })
                }
            }
        }
    }
}

@Composable
private fun SearchHelp(text: Int) {
    Text(
        stringResource(text),
        Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Cuántos van y, mientras busca, por dónde va: hasta la página del último encontrado. */
@Composable
private fun SearchStatus(search: BookSearch, bookPages: Int) {
    val count = search.hits.size
    val text = when {
        search.failed -> stringResource(R.string.reader_search_failed)
        search.limited -> stringResource(R.string.reader_search_limited, count)
        !search.running -> pluralStringResource(R.plurals.reader_search_count, count, count)
        count == 0 -> stringResource(R.string.reader_search_running)
        else -> stringResource(R.string.reader_search_running_count, count)
    }
    // Cada cifra nueva mientras busca sería una interrupción para quien usa TalkBack: se anuncia el final.
    val announced = if (search.running) Modifier else Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    if (search.failed || search.limited) {
        Surface(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp), RoundedCornerShape(12.dp), MaterialTheme.colorScheme.surfaceContainer) {
            Text(text, announced.padding(horizontal = 14.dp, vertical = 12.dp), style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    Text(text, announced.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    if (search.running) {
        val bar = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
        val page = search.hits.lastOrNull()?.page
        if (page == null || bookPages == 0) LinearProgressIndicator(bar) else LinearProgressIndicator({ page.toFloat() / bookPages }, bar)
    }
}

@Composable
private fun SearchHits(search: BookSearch, toc: List<TocEntry>, tocPages: List<Int?>, onHit: (Int) -> Unit) {
    val rows = remember(search.hits, toc, tocPages) {
        search.hits.withIndex().groupBy { currentTocEntry(tocPages, it.value.page) }.flatMap { (entry, hits) ->
            // Lo que va antes del primer capítulo, o un libro sin índice, no tiene título.
            listOfNotNull(toc.getOrNull(entry)?.let { SearchRow.Chapter(it.title, hits.size) }) + hits.map { SearchRow.Hit(it.index, it.value) }
        }
    }
    // Al volver de la página, la lista sigue por el resultado que se estaba viendo.
    val start = remember { (rows.indexOfFirst { it is SearchRow.Hit && it.index == search.current } - 1).coerceAtLeast(0) }
    LazyColumn(
        Modifier.fillMaxSize(),
        rememberLazyListState(initialFirstVisibleItemIndex = start),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        items(rows) { row ->
            when (row) {
                is SearchRow.Chapter -> ChapterRow(row)
                is SearchRow.Hit -> SearchHitRow(row.hit, onClick = { onHit(row.index) })
            }
        }
    }
}

private sealed interface SearchRow {
    data class Chapter(val title: String, val hits: Int) : SearchRow

    data class Hit(val index: Int, val hit: SearchHit) : SearchRow
}

@Composable
private fun ChapterRow(chapter: SearchRow.Chapter) {
    Row(
        // Con TalkBack, una sola parada: el capítulo y cuántos hay.
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            chapter.title,
            Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleSmall,
        )
        val count = pluralStringResource(R.plurals.reader_search_count, chapter.hits, chapter.hits)
        Text(
            chapter.hits.toString(),
            Modifier.semantics { contentDescription = count },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun SearchHitRow(hit: SearchHit, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val mark = SpanStyle(fontWeight = FontWeight.Bold, background = colors.primaryContainer)
    val text = hit.locator.text
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp)) {
        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                buildAnnotatedString {
                    append(hitLead(text.before.orEmpty()))
                    withStyle(mark) { append(text.highlight.orEmpty()) }
                    append(text.after.orEmpty())
                },
                Modifier.weight(1f).alignByBaseline(),
                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = MaterialTheme.typography.titleLarge.fontFamily),
                // Con la letra del sistema muy grande, en tres renglones no llegaría a verse lo buscado.
                maxLines = if (textScale() > 1.5f) 6 else 3,
                overflow = TextOverflow.Ellipsis,
            )
            hit.page?.let {
                val page = stringResource(R.string.reader_search_page, it)
                Text(
                    it.toString(),
                    Modifier.alignByBaseline().semantics { contentDescription = page },
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        HorizontalDivider()
    }
}

/** Con un resultado abierto en la página: la lista, el anterior, el siguiente, terminar y volver a donde se leía (MA-5). */
@Composable
internal fun SearchPill(controls: SearchControls, search: BookSearch, current: Int, modifier: Modifier = Modifier) {
    val steps = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BarButton(R.drawable.ic_list, R.string.reader_search_list, controls.onOpen)
            IconButton({ controls.onHit(current - 1, false) }, enabled = current > 0) {
                Icon(painterResource(R.drawable.ic_expand_less), stringResource(R.string.reader_search_previous))
            }
            // Las flechas dejan el foco en la barra: sin el pasaje, TalkBack no diría qué se ha encontrado.
            val passage = search.hits[current].locator.text.run { hitLead(before.orEmpty()) + highlight.orEmpty() + after.orEmpty() }
            val description = stringResource(R.string.reader_search_position_description, current + 1, search.hits.size, passage)
            val read = stringResource(R.string.reader_search_read)
            Text(
                stringResource(R.string.reader_search_position, current + 1, search.hits.size),
                Modifier.weight(1f, fill = false).padding(horizontal = 4.dp).semantics {
                    contentDescription = description
                    liveRegion = LiveRegionMode.Polite
                    onClick(read) {
                        controls.onHit(current, true)
                        true
                    }
                },
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = TextUnit.Unspecified),
                autoSize = MaterialTheme.typography.bodyLarge.shrinkToFit(),
            )
            IconButton({ controls.onHit(current + 1, false) }, enabled = current < search.hits.lastIndex) {
                Icon(painterResource(R.drawable.ic_expand_more), stringResource(R.string.reader_search_next))
            }
            BarButton(R.drawable.ic_close, R.string.reader_search_end, controls.onEnd)
        }
    }
    val back = @Composable {
        search.origin?.locations?.position?.let {
            TextButton(controls.onReturn) { Text(stringResource(R.string.reader_search_return, it)) }
        }
    }
    FloatingCard(modifier) {
        val window = LocalWindowInfo.current.containerSize
        // En horizontal hay ancho de sobra y falta alto.
        if (window.width > window.height) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                steps()
                back()
            }
        } else {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                steps()
                back()
            }
        }
    }
}
