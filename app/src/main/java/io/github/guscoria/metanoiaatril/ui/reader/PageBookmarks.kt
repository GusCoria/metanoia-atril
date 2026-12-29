package io.github.guscoria.metanoiaatril.ui.reader

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.publication.Locator

/** Principio de la página que se ve: adónde vuelve un marcador, y el texto con que se reconoce en las listas. */
class PageStart(val locator: Locator, val text: String)

/** null si la página aún no se puede leer. */
internal suspend fun EpubNavigatorFragment.pageStart(): PageStart? {
    val found = JSONTokener(evaluateJavascript("($PAGE_START_JS)()") ?: return null).nextValue() as? JSONObject ?: return null
    fun part(name: String) = found.optString(name).ifEmpty { null }
    val page = currentLocator.value
    return PageStart(
        page.copy(
            // La fracción del capítulo queda como último recurso, y para ordenar la lista.
            locations = page.locations.copy(otherLocations = part("selector")?.let { mapOf("cssSelector" to it) }.orEmpty()),
            text = Locator.Text(before = part("before"), highlight = part("text")),
        ),
        text = part("quote").orEmpty(),
    )
}

/** De [places] (id y ubicación), los que empiezan en lo que se ve (docs/14, MA-7); null si la página aún no se puede leer. */
internal suspend fun EpubNavigatorFragment.onVisiblePage(places: List<Pair<String, Locator>>, scroll: Boolean): Set<String>? {
    val chapter = currentLocator.value.href
    val here = places.filter { (_, place) -> place.href.isEquivalent(chapter) }
        .map { (id, place) -> JSONObject().put("id", id).put("locations", place.toJSON().opt("locations")).put("text", place.text.toJSON()) }
    if (here.isEmpty()) return emptySet()
    val ids = JSONTokener(evaluateJavascript("($ON_PAGE_JS)(${JSONArray(here)}, $scroll)") ?: return null).nextValue() as? JSONArray ?: return null
    return List(ids.length(), ids::getString).toSet()
}

/**
 * Principio de lo que se ve, con la forma de [ReaderFragment.PAGE_ANCHOR_JS] y sus primeras palabras (quote). Sin texto, la
 * imagen que haya; sin nada, vacío. El ancla que se guarda al cambiar la letra puede estar a mitad de la página: aquí no vale.
 */
internal const val PAGE_START_JS = """function() {
    const kept = window.atrilAnchor;
    window.atrilAnchor = null;
    const start = (${ReaderFragment.PAGE_ANCHOR_JS})(false), at = window.atrilAnchor;
    window.atrilAnchor = kept;
    if (!start) {
        const image = [...document.querySelectorAll('img, svg')].find(element => {
            const box = element.getBoundingClientRect();
            return box.width > 0 && box.right > 1 && box.left < innerWidth - 1 && box.bottom > 1 && box.top < innerHeight - 1;
        });
        return image ? { selector: (${ReaderFragment.PATH_JS})(image) } : {};
    }
    const paragraph = ${ReaderFragment.PARAGRAPH_JS};
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT);
    let node = at[0], block = paragraph(node);
    walker.currentNode = node;
    // Desde el principio de la palabra, que puede venir partida de la página anterior.
    let quote = node.data.slice(0, at[1]).match(/\S*$/)[0] + node.data.slice(at[1]);
    while (quote.length < 400 && (node = walker.nextNode())) {
        if (node.nodeType !== Node.TEXT_NODE) {
            if (node.localName === 'br') quote += ' ';
            continue;
        }
        const next = paragraph(node);
        quote += (next === block ? '' : ' ') + node.data;
        block = next;
    }
    return { ...start, quote };
}"""

/** Los id de places cuyo primer carácter (o su imagen o, a falta de los dos, su fracción del capítulo) está en lo que se ve. */
internal const val ON_PAGE_JS = """function(places, scroll) {
    const character = document.createRange();
    const boxOf = ({ locations, text }) => {
        const element = locations.cssSelector && document.querySelector(locations.cssSelector);
        if (element && !text.highlight) return element.getBoundingClientRect();
        const before = text.before || '';
        const found = element ? element.textContent.indexOf(before + text.highlight) : -1;
        if (found >= 0) {
            const walker = document.createTreeWalker(element, NodeFilter.SHOW_TEXT);
            for (let left = found + before.length; walker.nextNode(); left -= walker.currentNode.length) {
                if (left >= walker.currentNode.length) continue;
                character.setStart(walker.currentNode, left);
                character.setEnd(walker.currentNode, left + 1);
                return character.getBoundingClientRect();
            }
        }
        const view = document.scrollingElement;
        const x = locations.progression * view.scrollWidth - Math.abs(scrollX) + 2, y = locations.progression * view.scrollHeight - scrollY + 2;
        return { left: x, right: x, top: y, bottom: y };
    };
    return places.filter(place => {
        const box = boxOf(place);
        return scroll ? box.bottom > 1 && box.top < innerHeight - 1 : box.right > 1 && box.left < innerWidth - 1;
    }).map(place => place.id);
}"""
