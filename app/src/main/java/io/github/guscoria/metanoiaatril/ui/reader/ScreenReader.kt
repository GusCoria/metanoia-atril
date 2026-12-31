package io.github.guscoria.metanoiaatril.ui.reader

import android.graphics.PointF
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.html.cssSelector

// El libro con TalkBack encendido (docs/14, etapa 5). Sin él, nada de esto hace nada.

private fun EpubNavigatorFragment.withScreenReader() =
    context?.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true

/**
 * Pone el foco de TalkBack en el párrafo de [target] o, sin él, en el de lo recién seleccionado o el primero de la página. Si no, tras abrir el libro o un
 * salto se queda en el libro entero, y al deslizar empieza por el principio del capítulo: se perdía la página.
 */
@OptIn(ExperimentalReadiumApi::class)
internal suspend fun EpubNavigatorFragment.readFromHere(target: Locator? = null) {
    if (!withScreenReader()) return
    withTimeoutOrNull(ReaderFragment.CHAPTER_LOAD_TIMEOUT_MS) {
        if (target != null) currentLocator.first { it.href.isEquivalent(target.href) }
        while (evaluateJavascript("1") == null) delay(ReaderFragment.FOUND_DRAWN_POLL_MS)
    }
    delay(ReaderFragment.REFLOW_SETTLE_MS)
    // La página solo mueve su foco si antes lo tiene su vista; si ya lo tenía, hay que dárselo de nuevo: TalkBack solo deja
    // un botón de la app para seguir a una vista que lo acaba de recibir.
    publicationView.clearFocus()
    publicationView.requestFocus()
    evaluateJavascript("($READ_FROM_JS)(${target?.locations?.cssSelector?.let(JSONObject::quote)})")
}

/** Se llama con cada capítulo cargado; ver [WHOLE_PAGES_JS]. También recuerda lo último que se seleccionó. */
@OptIn(ExperimentalReadiumApi::class)
internal suspend fun EpubNavigatorFragment.keepPagesWhole() {
    if (withScreenReader()) evaluateJavascript(WHOLE_PAGES_JS)
}

/**
 * Dónde cuenta el toque que elige un renglón o una frase. TalkBack lee y activa párrafos enteros: al llegar deslizando, el toque
 * cae en medio, así que vale el principio de lo que se ve de ese párrafo. Sin él, o sin texto debajo, [point] tal cual.
 */
internal suspend fun EpubNavigatorFragment.pickedPoint(point: PointF, covered: Int): PointF {
    if (!withScreenReader()) return point
    val start = JSONTokener(evaluateJavascript("($PARAGRAPH_POINT_JS)(${point.x}, ${point.y}, $covered)") ?: return point).nextValue() as? JSONArray ?: return point
    return PointF(start.getDouble(0).toFloat(), start.getDouble(1).toFloat())
}

/** El centro del primer carácter que se ve del párrafo de un punto, sin contar lo que tapa la cabecera (covered). Todo en píxeles físicos. */
internal const val PARAGRAPH_POINT_JS = """function(x, y, covered) {
    const ratio = devicePixelRatio, caret = document.caretRangeFromPoint(x / ratio, y / ratio);
    const paragraph = caret && caret.startContainer.nodeType === Node.TEXT_NODE && (${ReaderFragment.PARAGRAPH_JS})(caret.startContainer);
    if (!paragraph) return null;
    const character = document.createRange(), walker = document.createTreeWalker(paragraph, NodeFilter.SHOW_TEXT);
    while (walker.nextNode()) {
        const node = walker.currentNode;
        for (let i = 0; i < node.length; i++) {
            if (!/\S/.test(node.data[i])) continue;
            character.setStart(node, i);
            character.setEnd(node, i + 1);
            const box = character.getBoundingClientRect();
            if (box.width && box.left > -1 && box.right < innerWidth + 1 && box.top > covered / ratio - 1 && box.bottom < innerHeight + 1) {
                return [(box.left + box.right) / 2 * ratio, (box.top + box.bottom) / 2 * ratio];
            }
        }
    }
    return null;
}"""

/** Da el foco al párrafo que toca, ver [readFromHere]; la página se queda donde está. */
internal const val READ_FROM_JS = """function(selector) {
    const at = window.atrilSelected ? [window.atrilSelected] : (${FIRST_CHARACTER_JS})();
    window.atrilSelected = null;
    const element = (selector && document.querySelector(selector)) || at && (${ReaderFragment.PARAGRAPH_JS})(at[0]);
    if (!element) return;
    window.atrilPage = Math.round(Math.abs(scrollX) / visualViewport.width);
    window.atrilStay = performance.now() + 1000;
    if (!element.hasAttribute('tabindex')) element.tabIndex = -1;
    element.style.outline = 'none';
    // Si ya lo tenía, seguido no contaría como cambio y TalkBack no se enteraría.
    element.blur();
    setTimeout(() => element.focus({ preventScroll: true }), 100);
}"""

/**
 * Al enfocar un párrafo partido entre dos páginas, TalkBack lo centra y quedaban media página de cada una. Se vuelve a una
 * entera: de esas dos, la que se estaba viendo; tras [READ_FROM_JS], siempre la misma. En continuo no hay nada que cuadrar.
 */
internal const val WHOLE_PAGES_JS = """(function () {
    if (window.atrilWholePages) return;
    window.atrilWholePages = true;
    const pages = () => Math.abs(scrollX) / visualViewport.width, whole = at => Math.abs(at - Math.round(at)) * visualViewport.width < 1;
    window.atrilPage = Math.round(pages());
    document.addEventListener('selectionchange', () => {
        if (!getSelection().isCollapsed) window.atrilSelected = getSelection().getRangeAt(0).startContainer;
    });
    let settled;
    addEventListener('scroll', () => {
        clearTimeout(settled);
        settled = setTimeout(() => {
            const at = pages(), stay = performance.now() < window.atrilStay;
            if (whole(at) && !stay) return window.atrilPage = Math.round(at);
            const page = stay ? window.atrilPage : Math.max(Math.floor(at + 0.49), Math.min(window.atrilPage, Math.ceil(at - 0.49)));
            if (at !== page) scrollTo(Math.sign(scrollX) * page * visualViewport.width, scrollY);
        }, 100);
    });
})()"""
