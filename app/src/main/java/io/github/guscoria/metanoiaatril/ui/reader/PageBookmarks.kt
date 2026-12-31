package io.github.guscoria.metanoiaatril.ui.reader

import android.graphics.PointF
import android.os.Parcel
import android.os.Parcelable
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.html.HtmlDecorationTemplate
import org.readium.r2.navigator.html.toCss
import org.readium.r2.shared.publication.Locator

/** Principio de la página que se ve o, en continuo, del renglón tocado: adónde vuelve un marcador, y el texto con que se reconoce en las listas. */
class PageStart(val locator: Locator, val text: String)

/** null si la página aún no se puede leer. */
internal suspend fun EpubNavigatorFragment.pageStart(): PageStart? = startFrom("($PAGE_START_JS)()")

/** El renglón o la imagen que hay en [point], en píxeles del navegador; null si ahí no hay nada que marcar. */
internal suspend fun EpubNavigatorFragment.lineAt(point: PointF): PageStart? = startFrom("($LINE_AT_JS)(${point.x}, ${point.y})")

private suspend fun EpubNavigatorFragment.startFrom(script: String): PageStart? {
    val found = JSONTokener(evaluateJavascript(script) ?: return null).nextValue() as? JSONObject ?: return null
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

/**
 * De [places] (id y ubicación), los que empiezan en lo que se ve (docs/14, MA-7); null si la página aún no se puede leer.
 * [covered], lo que tapa la cabecera por arriba en continuo, en píxeles.
 */
internal suspend fun EpubNavigatorFragment.onVisiblePage(places: List<Pair<String, Locator>>, scroll: Boolean, covered: Int): Set<String>? {
    val chapter = currentLocator.value.href
    val here = places.filter { (_, place) -> place.href.isEquivalent(chapter) }
        .map { (id, place) -> JSONObject().put("id", id).put("locations", place.toJSON().opt("locations")).put("text", place.text.toJSON()) }
    if (here.isEmpty()) return emptySet()
    val ids = JSONTokener(evaluateJavascript("($ON_PAGE_JS)(${JSONArray(here)}, $scroll, $covered / devicePixelRatio)") ?: return null).nextValue() as? JSONArray ?: return null
    return List(ids.length(), ids::getString).toSet()
}

/**
 * Principio de lo que se ve, con la forma de [ReaderFragment.PAGE_ANCHOR_JS] y sus primeras palabras (quote). Sin texto, la
 * imagen que haya; sin nada, vacío. El ancla que se guarda al cambiar la letra puede estar a mitad de la página: aquí no vale.
 * Con from ([nodo de texto, posición]), desde ahí.
 */
internal const val PAGE_START_JS = """function(from = null) {
    const kept = window.atrilAnchor;
    window.atrilAnchor = from;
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

/** Primer carácter del renglón que hay en un punto, en píxeles CSS: [nodo de texto, posición], o null si ahí no hay texto. */
internal const val LINE_START_JS = """function(x, y) {
    const caret = document.caretRangeFromPoint(x, y);
    const paragraph = caret && caret.startContainer.nodeType === Node.TEXT_NODE && (${ReaderFragment.PARAGRAPH_JS})(caret.startContainer);
    if (!paragraph) return null;
    const character = document.createRange(), walker = document.createTreeWalker(paragraph, NodeFilter.SHOW_TEXT);
    // El carácter visible más cercano a una posición, sin contarla, hacia delante (1) o hacia atrás (-1).
    const next = (node, i, step) => {
        walker.currentNode = node;
        for (i += step; node; node = step > 0 ? walker.nextNode() : walker.previousNode(), i = node && step < 0 ? node.length - 1 : 0) {
            for (; i >= 0 && i < node.length; i += step) {
                if (!/\S/.test(node.data[i])) continue;
                character.setStart(node, i);
                character.setEnd(node, i + 1);
                const box = character.getBoundingClientRect();
                if (box.width) return [node, i, box];
            }
        }
        return null;
    };
    const middle = found => (found[2].top + found[2].bottom) / 2, off = found => Math.abs(middle(found) - y);
    // El final de un renglón y el principio del siguiente son la misma posición: vale el que esté a la altura del dedo.
    const touched = [next(caret.startContainer, caret.startOffset, -1), next(caret.startContainer, caret.startOffset - 1, 1)]
        .filter(Boolean).sort((one, other) => off(one) - off(other))[0];
    if (!touched) return null;
    let first = touched;
    for (let before = touched; (before = next(before[0], before[1], -1)) && middle(before) > touched[2].top;) first = before;
    return first.slice(0, 2);
}"""

/** [PAGE_START_JS] desde el renglón de un punto, en píxeles físicos, como los da TapEvent; si es una imagen, ella; si no, null. */
internal const val LINE_AT_JS = """function(x, y) {
    x /= devicePixelRatio;
    y /= devicePixelRatio;
    const line = ($LINE_START_JS)(x, y);
    if (line) return ($PAGE_START_JS)(line);
    const touched = document.elementFromPoint(x, y), image = touched && touched.closest('img, svg');
    return image && { selector: (${ReaderFragment.PATH_JS})(image) };
}"""

/** Los id de places cuyo primer carácter (o su imagen o, a falta de los dos, su fracción del capítulo) está en lo que se ve; en continuo, sin lo que tapa la cabecera. */
internal const val ON_PAGE_JS = """function(places, scroll, covered = 0) {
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
        return scroll ? box.bottom > covered + 1 && box.top < innerHeight - 1 : box.right > 1 && box.left < innerWidth - 1;
    }).map(place => place.id);
}"""

/**
 * La cinta de un marcador en continuo (docs/03, §9.6): al lado de su renglón, en el margen que deja la página, y se mueve con él.
 * En paginado no se usa: allí marca la página entera y cuelga de la cabecera ([Ribbon]).
 */
internal data object LineRibbon : Decoration.Style {
    override fun describeContents() = 0

    override fun writeToParcel(dest: Parcel, flags: Int) = Unit

    @JvmField
    val CREATOR = object : Parcelable.Creator<LineRibbon> {
        override fun createFromParcel(source: Parcel) = LineRibbon

        override fun newArray(size: Int) = arrayOfNulls<LineRibbon>(size)
    }
}

/** A 5 px del final del texto, que en continuo ocupa toda la página menos su margen (20 px o más). TalkBack ya lo dice en el botón. */
internal val LINE_RIBBON_TEMPLATE = HtmlDecorationTemplate(
    layout = HtmlDecorationTemplate.Layout.BOUNDS,
    width = HtmlDecorationTemplate.Width.PAGE,
    element = {
        """<div aria-hidden="true"><div style="position: absolute; top: calc(0.65em - 10px); right: calc(var(--RS__pageGutter) - 15px); width: 10px; height: 20px;
            background-color: ${RIBBON_COLOR.toArgb().toCss()} !important; clip-path: polygon(0 0, 100% 0, 100% 100%, 50% 76%, 0 100%)"></div></div>"""
    },
)
