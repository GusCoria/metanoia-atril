package io.github.guscoria.metanoiaatril.epub

import org.readium.r2.shared.publication.Layout
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.resource.TransformingContainer
import org.readium.r2.shared.util.resource.map

/**
 * Ajusta el texto al ancho de la pantalla, al servir cada página y sin tocar el archivo:
 * - Quita el límite de 40 letras por renglón de ReadiumCSS, que dejaba grandes márgenes en horizontal. Va aquí porque en
 *   modo continuo Readium lo fuerza, y cambiarlo con la página ya cargada movería la posición de lectura.
 * - Con la letra tan grande que apenas caben unas palabras, deja de justificar: se abrían huecos enormes. Alinear no
 *   cambia los renglones, así que tampoco mueve la posición.
 */
internal fun Publication.Builder.fitPagesToScreen() {
    // En los de maquetación fija, el ancho es parte del diseño.
    if (manifest.metadata.layout == Layout.FIXED) return
    val pages = manifest.readingOrder.map { it.url() }.toSet()
    container = TransformingContainer(container) { url, resource ->
        if (url in pages) resource.map { Try.success(insertPageFit(it)) } else resource
    }
}

/** Sin `</head>` (o en UTF-16), o si ya se insertó, la página queda como estaba. */
internal fun insertPageFit(html: ByteArray): ByteArray {
    // Byte a byte: no hace falta saber la codificación, porque lo que se busca y lo que se añade es ASCII.
    val text = html.toString(Charsets.ISO_8859_1)
    val head = text.indexOf("</head>", ignoreCase = true)
    if (head == -1 || MARK in text) return html
    return StringBuilder(text).insert(head, PAGE_FIT).toString().toByteArray(Charsets.ISO_8859_1)
}

/** Anchura mínima del renglón para justificar, en veces el tamaño de la letra: unas 30 letras. */
private const val MIN_JUSTIFIED_WIDTH = 15

private const val MARK = "data-atril-loose"

// :not(#_) solo da prioridad sobre las reglas !important de ReadiumCSS. La hoja se crea desde el script porque, si ve una
// etiqueta de estilo en la página, Readium supone que el libro trae los suyos y no aplica los predeterminados.
private val PAGE_FIT = """
<script type="text/javascript">//<![CDATA[
(function () {
  var sheet = document.createElement('style');
  sheet.textContent = ':root body:not(#_) { max-width: none !important; }' +
    ':root [$MARK]:not(#_) { text-align: start !important; }';
  document.head.appendChild(sheet);
  function fit() {
    var all = Array.from(document.querySelectorAll('body, body *'));
    all.forEach(function (e) { e.removeAttribute('$MARK'); });
    all.filter(function (e) {
      if (!e.clientWidth) return false;
      var css = getComputedStyle(e);
      return css.textAlign === 'justify' && e.clientWidth < $MIN_JUSTIFIED_WIDTH * parseFloat(css.fontSize);
    }).forEach(function (e) { e.setAttribute('$MARK', ''); });
  }
  document.addEventListener('DOMContentLoaded', function () {
    fit();
    // Al girar cambia el ancho; al mover los ajustes, Readium cambia el estilo de la raiz.
    new ResizeObserver(fit).observe(document.body);
    new MutationObserver(fit).observe(document.documentElement, { attributes: true, attributeFilter: ['style'] });
  });
})();
//]]></script>
""".trimIndent()
