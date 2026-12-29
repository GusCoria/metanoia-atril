package io.github.guscoria.metanoiaatril.ui.reader

import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.WebView
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONException
import org.readium.r2.navigator.epub.EpubNavigatorFragment

/*
 * Seguir un resaltado en la página siguiente (S-2). Readium solo deja seleccionar lo que se ve y la app no puede poner
 * una selección con tiradores. Así que, si lo resaltado llega al final de la página, al pasar a la siguiente se
 * simula una pulsación larga sobre su primera palabra: Android la selecciona como si la hubiera tocado el usuario, que
 * arrastra el tirador hasta donde quiera. Al resaltarlo en el mismo color se une con lo anterior (N-19).
 */

/** true si el texto que sigue a la selección ya no está en la página visible (sigue en la siguiente). */
internal suspend fun EpubNavigatorFragment.selectionContinuesOnNextPage(): Boolean =
    evaluateJavascript(SELECTION_CONTINUES_JS) == "true"

/** Deja la selección solo con lo que se ve en la página (ver [CLAMP_SELECTION_JS]). */
internal suspend fun EpubNavigatorFragment.clampSelectionToPage() {
    evaluateJavascript(CLAMP_SELECTION_JS)
}

/** Impide que la página se mueva mientras haya selección (ver [LOCK_PAGE_JS]). Solo en paginado. */
internal suspend fun EpubNavigatorFragment.lockPageWhileSelecting() {
    evaluateJavascript(LOCK_PAGE_JS)
}

/** Deja desplazar el texto mientras haya selección (ver [SCROLL_WHILE_SELECTING_JS]). Solo en continuo. */
internal suspend fun EpubNavigatorFragment.allowScrollWhileSelecting() {
    evaluateJavascript(SCROLL_WHILE_SELECTING_JS)
}

/** Mantiene los tiradores en los extremos de la selección (ver [HANDLES_IN_PLACE_JS]). Una vez por capítulo cargado. */
internal suspend fun EpubNavigatorFragment.keepHandlesInPlace() {
    evaluateJavascript(HANDLES_IN_PLACE_JS)
}

/** Pulsación larga sobre la primera palabra visible; false si no la encontró. */
internal suspend fun EpubNavigatorFragment.longPressFirstWord(): Boolean {
    val point = try {
        evaluateJavascript(FIRST_WORD_JS)?.takeIf { it.startsWith("[") }?.let(::JSONArray) ?: return false
    } catch (_: JSONException) {
        return false
    }
    val webView = visibleWebView(view ?: return false) ?: return false
    // Coordenadas CSS de la página → píxeles de la vista.
    val ratio = point.getDouble(2).toFloat()
    val x = point.getDouble(0).toFloat() * ratio
    val y = point.getDouble(1).toFloat() * ratio
    val downTime = SystemClock.uptimeMillis()
    webView.dispatchTouchEvent(touch(downTime, downTime, MotionEvent.ACTION_DOWN, x, y))
    delay(ViewConfiguration.getLongPressTimeout() + LONG_PRESS_MARGIN_MS)
    webView.dispatchTouchEvent(touch(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, y))
    return true
}

/** La página que se ve: el navegador guarda varias a los lados. */
private fun visibleWebView(root: View): WebView? {
    val rootRect = Rect().also { root.getGlobalVisibleRect(it) }
    fun search(view: View): WebView? {
        if (view is WebView) {
            val rect = Rect()
            return view.takeIf { it.isShown && it.getGlobalVisibleRect(rect) && rect.contains(rootRect.centerX(), rootRect.centerY()) }
        }
        if (view !is ViewGroup) return null
        for (i in 0 until view.childCount) search(view.getChildAt(i))?.let { return it }
        return null
    }
    return search(root)
}

private fun touch(downTime: Long, time: Long, action: Int, x: Float, y: Float): MotionEvent {
    val properties = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_FINGER }
    val coords = MotionEvent.PointerCoords().apply { this.x = x; this.y = y; pressure = 1f; size = 1f }
    return MotionEvent.obtain(downTime, time, action, 1, arrayOf(properties), arrayOf(coords), 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
}

private const val LONG_PRESS_MARGIN_MS = 150L

/** Primer carácter visible tras el final de la selección: si cae fuera de la pantalla, sigue en la página siguiente. */
private const val SELECTION_CONTINUES_JS = """
(function () {
  var s = window.getSelection();
  if (!s || !s.rangeCount) return false;
  var r = s.getRangeAt(0);
  var w = window.innerWidth, h = window.innerHeight;
  var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
  var n = r.endContainer, i = r.endOffset;
  if (n.nodeType !== 3) { walker.currentNode = n.childNodes[i] || n; n = walker.nextNode(); i = 0; } else { walker.currentNode = n; }
  while (n) {
    var t = n.textContent;
    for (; i < t.length; i++) {
      if (/\S/.test(t[i])) {
        var c = document.createRange(); c.setStart(n, i); c.setEnd(n, i + 1);
        var b = c.getBoundingClientRect();
        return b.left >= w - 1 || b.top >= h - 1;
      }
    }
    n = walker.nextNode(); i = 0;
  }
  return false;
})()
"""

/**
 * Si un extremo de la selección cae fuera de la pantalla (en la columna de la página siguiente o de la anterior), la
 * acorta al primer y al último carácter visibles. Devuelve true si la cambió.
 */
private const val CLAMP_SELECTION_JS = """
(function () {
  var s = window.getSelection();
  if (!s || !s.rangeCount || s.isCollapsed) return false;
  var r = s.getRangeAt(0), w = window.innerWidth, h = window.innerHeight;
  function visible(n, i) {
    var c = document.createRange(); c.setStart(n, i); c.setEnd(n, i + 1);
    var b = c.getBoundingClientRect();
    return b.width > 0 && b.left >= -1 && b.right <= w + 1 && b.top >= -1 && b.bottom <= h + 1;
  }
  var root = r.commonAncestorContainer.nodeType === 3 ? r.commonAncestorContainer.parentNode : r.commonAncestorContainer;
  var walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT), chars = [], n;
  while ((n = walker.nextNode())) {
    if (!r.intersectsNode(n)) continue;
    var t = n.textContent, a = n === r.startContainer ? r.startOffset : 0, z = n === r.endContainer ? r.endOffset : t.length;
    for (var i = a; i < z; i++) if (/\S/.test(t[i])) chars.push([n, i]);
  }
  if (!chars.length) return false;
  var head = chars[0], tail = chars[chars.length - 1];
  if (visible(head[0], head[1]) && visible(tail[0], tail[1])) return false;
  var first = null, last = null;
  for (var k = 0; k < chars.length; k++) if (visible(chars[k][0], chars[k][1])) { if (!first) first = chars[k]; last = chars[k]; }
  if (!first) return false;
  s.setBaseAndExtent(first[0], first[1], last[0], last[1] + 1);
  return true;
})()
"""

/**
 * Al arrastrar un tirador en un párrafo que viene de la página anterior, el WebView se desplaza hacia ella, pero Readium
 * ignora ese movimiento mientras hay selección (R2BasicWebView.onOverScrolled): se ve una página y el dedo selecciona en
 * otra (S-7). Aquí se deshace cada desplazamiento hasta que la selección termina. No basta con el aviso de scroll, que
 * llega en el cuadro siguiente: si antes se mueve el dedo, toca la página anterior y la selección parpadea (S-13). Por
 * eso se deshace también al cambiar la selección, que se avisa antes.
 */
private const val LOCK_PAGE_JS = """
(function () {
  var page = document.scrollingElement, x = page.scrollLeft;
  function unlock() {
    window.removeEventListener('scroll', window.atrilPageLock);
    document.removeEventListener('selectionchange', window.atrilPageLock);
  }
  unlock();
  window.atrilPageLock = function () {
    if (window.getSelection().isCollapsed) unlock();
    else if (page.scrollLeft !== x) page.scrollLeft = x;
  };
  window.addEventListener('scroll', window.atrilPageLock);
  document.addEventListener('selectionchange', window.atrilPageLock);
})()
"""

/**
 * Readium descarta todo desplazamiento del WebView mientras hay selección (R2BasicWebView.onOverScrolled), para que en
 * paginado no se cambie de columna al arrastrar un tirador. En continuo eso impide bajar con texto seleccionado (S-9).
 * Readium lo sabe por su aviso Android.onSelectionStart(); aquí se le avisa de lo contrario tras cada cambio de la
 * selección, hasta que termina. Con el aviso apagado, Readium también entrega como toque normal el que quita la
 * selección: el fragmento lo ignora.
 */
private const val SCROLL_WHILE_SELECTING_JS = """
(function () {
  document.removeEventListener('selectionchange', window.atrilFreeScroll);
  window.atrilFreeScroll = function () {
    if (window.getSelection().isCollapsed) document.removeEventListener('selectionchange', window.atrilFreeScroll);
    else Android.onSelectionEnd();
  };
  document.addEventListener('selectionchange', window.atrilFreeScroll);
  window.atrilFreeScroll();
})()
"""

/**
 * Fallo del WebView: si la selección empieza en una de las dos primeras letras de un párrafo con alguna palabra partida,
 * confunde su posición con la del guion y dibuja el tirador al final de esa línea (S-10). Un ::before vacío y aislado,
 * que no ocupa sitio, aparta esas posiciones. Tiene que estar antes de que el WebView dibuje los tiradores: al
 * avisar de la selección ya es tarde y se ve el salto. Por eso se pone al apoyar el dedo, en el párrafo que hay debajo
 * y en los vecinos, y después sigue a los extremos de la selección. Va en una hoja de estilos, sin tocar el texto ni
 * los atributos, y sin prioridad: si el libro ya usa ese ::before, manda el suyo.
 */
private const val HANDLES_IN_PLACE_JS = """
(function () {
  if (window.atrilHandles) return;
  window.atrilHandles = true;
  var style = document.createElement('style');
  document.head.prepend(style);
  function paragraph(node) {
    var e = node.nodeType === 1 ? node : node.parentElement;
    while (e && e !== document.body && getComputedStyle(e).display === 'inline') e = e.parentElement;
    if (!e || e === document.body || !/^(block|list-item|flow-root|table-cell)$/.test(getComputedStyle(e).display)) return null;
    var path = [];
    for (; e !== document.body; e = e.parentElement) {
      path.unshift(':nth-child(' + (Array.from(e.parentElement.children).indexOf(e) + 1) + ')');
    }
    return ':where(' + ['body'].concat(path).join(' > ') + ')::before';
  }
  function prepare(nodes) {
    var paragraphs = nodes.map(paragraph).filter(Boolean);
    var css = paragraphs.length ? paragraphs.join(', ') + ' { content: ""; unicode-bidi: isolate; }' : '';
    if (style.textContent !== css) style.textContent = css;
  }
  document.addEventListener('touchstart', function (event) {
    if (!window.getSelection().isCollapsed) return;
    var x = event.touches[0].clientX, y = event.touches[0].clientY;
    prepare([y, y - 20, y + 20].map(function (at) {
      var caret = document.caretRangeFromPoint(x, at);
      return caret && caret.startContainer;
    }).filter(Boolean));
  }, { capture: true, passive: true });
  document.addEventListener('selectionchange', function () {
    var s = window.getSelection();
    if (s.isCollapsed) return;
    var r = s.getRangeAt(0);
    prepare([r.startContainer, r.endContainer]);
  });
})()
"""

/** Primer carácter visible: [nodo de texto, posición, rectángulo], o null. Un píxel de margen, por el redondeo. */
internal const val FIRST_CHARACTER_JS = """function () {
  var w = window.innerWidth, h = window.innerHeight;
  var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
  var n;
  while ((n = walker.nextNode())) {
    var all = document.createRange(); all.selectNodeContents(n);
    var rects = all.getClientRects(), visible = false;
    for (var k = 0; k < rects.length; k++) {
      var q = rects[k];
      if (q.width > 0 && q.right > 0 && q.left < w && q.bottom > 0 && q.top < h) { visible = true; break; }
    }
    if (!visible) continue;
    var t = n.textContent;
    for (var i = 0; i < t.length; i++) {
      if (!/\S/.test(t[i])) continue;
      var c = document.createRange(); c.setStart(n, i); c.setEnd(n, i + 1);
      var b = c.getBoundingClientRect();
      if (b.width > 0 && b.left >= -1 && b.right <= w + 1 && b.top >= -1 && b.bottom <= h + 1) return [n, i, b];
    }
  }
  return null;
}"""

/** Centro de la primera palabra visible, en coordenadas CSS, y la escala de la pantalla: [x, y, devicePixelRatio]. */
private const val FIRST_WORD_JS = """
(function () {
  var first = ($FIRST_CHARACTER_JS)();
  return first && [first[2].left + first[2].width / 2, first[2].top + first[2].height / 2, window.devicePixelRatio];
})()
"""
