package io.github.guscoria.metanoiaatril.ui.reader

import android.view.View.MeasureSpec
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumentada: el texto al que se vuelve al cambiar ajustes depende de cómo queda maquetado. */
@RunWith(AndroidJUnit4::class)
class PageAnchorTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var web: WebView

    @Before
    fun cargar() {
        val ready = CountDownLatch(1)
        // Un solo párrafo de varias páginas: volver a su inicio sería volver al principio.
        val text = (0 until 3000).joinToString(" ") { "palabra$it" }
        instrumentation.runOnMainSync {
            web = WebView(instrumentation.targetContext)
            web.settings.javaScriptEnabled = true
            web.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) = ready.countDown()
            }
            web.measure(MeasureSpec.makeMeasureSpec(900, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(1200, MeasureSpec.EXACTLY))
            web.layout(0, 0, 900, 1200)
            web.loadDataWithBaseURL(null, "<!DOCTYPE html><body style='margin:0'><p style='margin:0'>$text</p></body>", "text/html", "utf-8", null)
        }
        assertTrue(ready.await(20, TimeUnit.SECONDS))
    }

    @After
    fun cerrar() = instrumentation.runOnMainSync { web.destroy() }

    @Test
    fun enContinuoNoRetrocedeConAjustesSeguidos() = check(
        scroll = true,
        prepare = "",
        go = "view.scrollTop += box.top",
        turn = "view.scrollTop += innerHeight",
    )

    @Test
    fun enPaginadoNoRetrocedeConAjustesSeguidos() = check(
        scroll = false,
        prepare = "document.documentElement.style.cssText = 'height:100vh;column-width:100vw;column-gap:0'",
        go = "view.scrollLeft = Math.floor((box.left + view.scrollLeft + 1) / innerWidth) * innerWidth",
        turn = "view.scrollLeft += innerWidth",
    )

    /** Lo que hace Readium al saltar en continuo: poner el texto arriba, hasta donde dé el capítulo. */
    @Test
    fun laFraseLeidaNoQuedaBajoLaCabeceraNiFueraAlFinal() {
        val tops = JSONArray(
            evaluate(
                """(function () {
                    const text = document.querySelector('p').firstChild, range = document.createRange(), out = [];
                    window.readium = { scrollToLocator: at => {
                        range.setStart(text, at); range.setEnd(text, at + 1);
                        document.scrollingElement.scrollTop += range.getBoundingClientRect().top;
                        return true;
                    } };
                    for (const at of [text.length / 2 | 0, text.length - 1]) {
                        (${ReaderFragment.SCROLL_BELOW_JS})(at, 40);
                        const box = range.getBoundingClientRect();
                        out.push(Math.round(box.top), Math.round(innerHeight - box.bottom));
                    }
                    return out;
                })()""",
            ),
        ).let { list -> List(list.length()) { list.getInt(it) } }
        assertEquals("$tops", 40, tops[0])
        assertTrue("$tops", tops[2] >= 40 && tops[3] >= 0)
    }

    /** TalkBack centra lo que enfoca: entre dos páginas, se vuelve a la que se veía (docs/14, etapa 5). */
    @Test
    fun conTalkBackNoQuedanDosMediasPaginasYSeVuelveALoSeleccionado() {
        fun page(js: String): Double {
            evaluate("(function () { $js; window.dispatchEvent(new Event('scroll')); })()")
            Thread.sleep(400)
            return evaluate("scrollX / visualViewport.width").toDouble()
        }
        page("document.body.innerHTML = '<p>' + 'una '.repeat(300) + '</p><p id=b>' + 'dos '.repeat(3000) + '</p>'; document.documentElement.style.cssText = 'height:100vh;column-width:100vw;column-gap:0'; $WHOLE_PAGES_JS")
        assertEquals(2.0, page("scrollTo(2 * visualViewport.width, 0)"), 0.01)
        assertEquals("a medias hacia delante", 2.0, page("scrollTo(2.5 * visualViewport.width, 0)"), 0.01)
        assertEquals("a medias hacia atrás", 2.0, page("scrollTo(1.5 * visualViewport.width, 0)"), 0.01)
        assertEquals("un párrafo lejano", 5.0, page("scrollTo(5.5 * visualViewport.width, 0)"), 0.01)
        page("scrollTo(0, 0); getSelection().setBaseAndExtent(b.firstChild, 0, b.firstChild, 3)")
        assertEquals("la página no se mueve", 0.0, page("getSelection().removeAllRanges(); ($READ_FROM_JS)(null)"), 0.01)
        assertEquals("\"b\"", evaluate("document.activeElement.id"))
    }

    /** El buscador da el texto sin guiones ocultos y con los espacios arreglados; la página lo tiene como venga en el libro. */
    @Test
    fun elResultadoDeUnaBusquedaSeEncuentraTalComoEstaEnLaPagina() {
        val refrain = "<p>baila la\n   luna</p>".repeat(6)
        val found = JSONArray(
            evaluate(
                """(function () {
                    document.body.innerHTML = `<p>un dragón</p><p>otro dra\u00adgón <i>ver</i>de</p><p>fin</p><p>de todo</p>$refrain`;
                    const refrain = 'baila la luna ', find = ${ReaderFragment.FOUND_TEXT_JS};
                    return [
                        find('un dragón otro ', 'dragón', ' verde', 0),
                        find('dragón ', 'verde', ' fin', 0),
                        find('verde ', 'fin de', ' todo', 0),
                        find(refrain + 'baila la ', 'luna', ' ' + refrain, 2),
                        find('', 'gato', '', 0),
                    ].map(it => it && [it.before, it.text, it.after, it.selector].join('|'));
                })()""",
            ),
        ).let { list -> List(list.length()) { if (list.isNull(it)) null else list.getString(it) } }
        assertEquals(
            listOf(
                "otro |dra\u00adgón| verde|body > :nth-child(2)",
                "otro dra\u00adgón |verde||body > :nth-child(2)",
                // En dos párrafos: el elemento que contiene los dos.
                "un dragónotro dra\u00adgón verde|finde| todo" + "baila la\n   luna".repeat(6) + "|body",
                // La primera repetición con ese mismo pasaje es la segunda estrofa; dos después, la cuarta.
                "baila la\n   |luna||body > :nth-child(8)",
                null,
            ),
            found,
        )
    }

    /**
     * La cinta (docs/14, MA-7) sale en una sola página: la que tenga el texto con que empezaba la marcada, sea cual sea la letra.
     * Cada palabra va en su etiqueta, para saber por otro camino en qué página está.
     */
    @Test
    fun laCintaSigueALaPaginaMarcadaAlCambiarLaLetra() {
        val result = JSONObject(
            evaluate(
                """(function () {
                    const words = Array.from({ length: 2000 }, (_, i) => '<i id="w' + i + '">palabra' + i + '</i>' + ((i + 1) % 50 ? ' ' : '</p>\n<p>'));
                    document.body.innerHTML = '<p>' + words.join('') + '</p><p style="break-before:column"><svg width="50" height="50"></svg></p>';
                    document.documentElement.style.cssText = 'height:100vh;column-width:100vw;column-gap:0';
                    const view = document.scrollingElement, start = $PAGE_START_JS, onPage = $ON_PAGE_JS;
                    const turn = page => view.scrollLeft = page * innerWidth, pages = () => Math.floor(view.scrollWidth / innerWidth + 0.01);
                    // El ancla de un cambio de letra anterior, a mitad de la página, no cuenta.
                    turn(1);
                    const middle = [...document.querySelectorAll('i')].map(word => [word, word.getBoundingClientRect()])
                        .find(([, box]) => box.left >= 0 && box.right <= innerWidth && box.top > 50);
                    window.atrilAnchor = [middle[0].firstChild, 3];
                    const kept = window.atrilAnchor;
                    const places = [0, 1, 4, pages() - 1].map(page => {
                        turn(page);
                        const at = start();
                        return { id: at.quote || 'imagen', page, quote: at.quote,
                            locations: { cssSelector: at.selector, progression: page / pages() }, text: { before: at.before, highlight: at.text } };
                    });
                    const seen = [], expected = [];
                    for (const size of ['', '29px', '13px']) {
                        document.body.style.fontSize = size;
                        const found = places.map(() => []), real = places.map(place => {
                            turn(0);
                            const element = place.quote ? document.getElementById('w' + place.quote.match(/\d+/)[0]) : document.querySelector('svg');
                            return [Math.floor((element.getClientRects()[0].left + 1) / innerWidth)];
                        });
                        for (let page = 0; page < pages(); page++) {
                            turn(page);
                            onPage(places, false).forEach(id => found[places.findIndex(place => place.id === id)].push(page));
                        }
                        seen.push(found);
                        expected.push(real);
                    }
                    return { seen, expected, first: places.map(place => place.page), kept: window.atrilAnchor === kept,
                        quote: places[0].quote.slice(0, 26) };
                })()""",
            ),
        )
        assertEquals(result.getJSONArray("expected").toString(), result.getJSONArray("seen").toString())
        assertEquals("Con la letra con que se marcaron, en su página", result.getJSONArray("first").toString(), result.getJSONArray("seen").getJSONArray(0).toString().replace(Regex("\\[(\\d+)]"), "$1"))
        assertTrue(result.getBoolean("kept"))
        assertEquals("palabra0 palabra1 palabra2", result.getString("quote"))
    }

    /**
     * En continuo se marca el renglón tocado (docs/03, §9.6), se toque donde se toque: aquí, en sus dos extremos y en medio. Cada
     * palabra va en su etiqueta, para saber por otro camino cuál abre el renglón.
     */
    @Test
    fun seMarcaElRenglonTocadoYLoTapadoPorLaCabeceraNoCuenta() {
        val result = JSONObject(
            evaluate(
                """(function () {
                    document.body.innerHTML = '<p style="margin:0 20px;text-align:justify"><b style="float:left;font-size:3em">E</b>' + Array.from({ length: 400 }, (_, i) =>
                        '<i>pal' + i + '</i>' + (i % 7 ? '' : '<sup>' + i + '</sup>')).join(' ') + '</p><p><svg id="lamina" width="50" height="50" style="display:block"></svg></p>';
                    const lines = [];
                    for (const word of document.querySelectorAll('i')) {
                        const box = word.getBoundingClientRect(), last = lines[lines.length - 1];
                        if (last && Math.abs(last.top - box.top) < 5) last.right = box.right;
                        else lines.push({ word: word.textContent, left: box.left, right: box.right, top: box.top, bottom: box.bottom });
                    }
                    const at = $LINE_AT_JS, tap = (x, y) => at(x * devicePixelRatio, y * devicePixelRatio);
                    const shown = lines.filter(line => line.bottom < innerHeight), wrong = [];
                    shown.forEach((line, i) => {
                        const y = (line.top + line.bottom) / 2, word = i ? line.word : 'E' + line.word;
                        for (const x of [line.left + 1, (line.left + line.right) / 2, line.right - 1, line.right + 15]) {
                            const quote = tap(x, y).quote;
                            if (!quote.startsWith(word)) wrong.push([word, x, quote.slice(0, 20)]);
                        }
                    });
                    const line = shown[4], start = tap(line.right - 1, line.top + 5);
                    const place = { id: 'cinco', locations: { cssSelector: start.selector }, text: { before: start.before, highlight: start.text } };
                    const onPage = covered => ($ON_PAGE_JS)([place], true, covered).length;
                    const seen = [onPage(0), onPage(line.top), onPage(line.bottom + 5)];
                    // Con TalkBack se elige el párrafo: su principio o, si lo tapa la cabecera, el primer renglón que se ve.
                    const paragraph = covered => {
                        const [x, y] = ($PARAGRAPH_POINT_JS)((line.left + 60) * devicePixelRatio, (line.top + 5) * devicePixelRatio, covered * devicePixelRatio);
                        return at(x, y).quote.split(' ')[0];
                    };
                    const read = [paragraph(0), paragraph(shown[2].top + 5).startsWith(shown[3].word)];
                    lamina.scrollIntoView();
                    const image = lamina.getBoundingClientRect();
                    return { lines: shown.length, wrong, seen, read, image: document.querySelector(tap(image.left + 25, image.top + 25).selector).id };
                })()""",
            ),
        )
        assertTrue("$result", result.getInt("lines") > 5)
        assertEquals("[]", result.getJSONArray("wrong").toString())
        assertEquals("a la vista, justo debajo de la cabecera y tapado", "[1,1,0]", result.getJSONArray("seen").toString())
        assertEquals("la letra grande, la palabra y su superíndice", "[\"Epal00\",true]", result.getJSONArray("read").toString())
        assertEquals("lamina", result.getString("image"))
    }

    /** Pasa dos páginas, cambia la letra varias veces volviendo cada vez al ancla ([go]) y luego pasa otra ([turn]). */
    private fun check(scroll: Boolean, prepare: String, go: String, turn: String) {
        val anchors = JSONArray(
            evaluate(
                """(function () {
                    const view = document.scrollingElement, out = [];
                    const anchor = () => out.push((${ReaderFragment.PAGE_ANCHOR_JS})($scroll).text.split(' ')[0]);
                    $prepare; $turn; $turn; anchor();
                    for (const size of [29, 17, 23, 13, 16]) {
                        document.body.style.fontSize = size + 'px';
                        const c = document.createRange(), at = window.atrilAnchor;
                        c.setStart(at[0], at[1]); c.setEnd(at[0], at[1] + 1);
                        const box = c.getBoundingClientRect();
                        $go; anchor();
                    }
                    $turn; anchor();
                    return out;
                })()""",
            ),
        ).let { list -> List(list.length()) { list.getString(it) } }
        assertNotEquals("palabra0", anchors.first())
        assertEquals("$anchors", List(6) { anchors.first() }, anchors.take(6))
        assertNotEquals("$anchors", anchors.first(), anchors.last())
    }

    private fun evaluate(script: String): String {
        val done = CountDownLatch(1)
        var result = ""
        instrumentation.runOnMainSync { web.evaluateJavascript(script) { result = it; done.countDown() } }
        assertTrue(done.await(20, TimeUnit.SECONDS))
        return result
    }
}
