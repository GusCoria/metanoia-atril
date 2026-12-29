package io.github.guscoria.metanoiaatril.ui.reader

import android.view.View.MeasureSpec
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.json.JSONArray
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
