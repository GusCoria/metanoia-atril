package io.github.guscoria.metanoiaatril.ui.reader

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.guscoria.metanoiaatril.R
import io.github.guscoria.metanoiaatril.data.book.BookRepository
import javax.inject.Inject
import kotlinx.coroutines.launch
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.util.DirectionalNavigationAdapter
import org.readium.r2.shared.ExperimentalReadiumApi

/**
 * Anfitrión del navegador EPUB de Readium (D-LEC-1). Existe porque Readium exige fijar la
 * FragmentFactory antes de super.onCreate, algo que AndroidFragment de Compose no permite hacer directamente.
 */
@OptIn(ExperimentalReadiumApi::class)
@AndroidEntryPoint
class ReaderFragment : Fragment() {

    @Inject lateinit var session: ReaderSession

    @Inject lateinit var repository: BookRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        val book = session.current
        childFragmentManager.fragmentFactory = book?.let(::navigatorFactory) ?: EpubNavigatorFragment.createDummyFactory()
        super.onCreate(savedInstanceState)
        // Nunca se usa el navegador que Android restaura: su estado puede ser antiguo (Compose lo guarda en otro
        // momento) y, tras la muerte del proceso, llega sin publicación y falla. Se descarta y onCreateView crea uno
        // nuevo desde OpenBook.lastLocator, que se actualiza en cada cambio de página y, tras la muerte del proceso,
        // viene de Room.
        childFragmentManager.findFragmentByTag(NAVIGATOR_TAG)?.let {
            childFragmentManager.beginTransaction().remove(it).commitNow()
        }
        // Sin publicación abierta (proceso recreado), este fragmento sobra: ReaderScreen crea otro cuando esté lista.
        if (book == null) parentFragmentManager.beginTransaction().remove(this).commit()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val root = FragmentContainerView(requireContext()).apply { id = R.id.reader_navigator_container }
        val book = session.current
        if (book != null && childFragmentManager.findFragmentByTag(NAVIGATOR_TAG) == null) {
            childFragmentManager.fragmentFactory = navigatorFactory(book)
            childFragmentManager.beginTransaction()
                .replace(R.id.reader_navigator_container, EpubNavigatorFragment::class.java, Bundle(), NAVIGATOR_TAG)
                .commitNow()
        }
        return root
    }

    private fun navigatorFactory(book: OpenBook) = EpubNavigatorFactory(book.publication).createFragmentFactory(
        initialLocator = book.lastLocator,
        // ReaderScreen ya aplica las barras del sistema. Si Readium también las aplica, lo hace tras la
        // primera maquetación, el texto se repagina y la posición restaurada retrocede una página.
        configuration = EpubNavigatorFragment.Configuration().apply { shouldApplyInsetsPadding = false },
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val book = session.current ?: return
        val navigator = childFragmentManager.findFragmentByTag(NAVIGATOR_TAG) as? EpubNavigatorFragment ?: return
        // Toques en los bordes y teclas de dirección cambian de página.
        navigator.addInputListener(DirectionalNavigationAdapter(navigator))
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                navigator.currentLocator.collect { locator ->
                    book.lastLocator = locator
                    repository.savePosition(book.bookId, locator)
                }
            }
        }
    }

    private companion object {
        const val NAVIGATOR_TAG = "EpubNavigatorFragment"
    }
}
