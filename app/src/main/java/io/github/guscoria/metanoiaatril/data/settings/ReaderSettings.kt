package io.github.guscoria.metanoiaatril.data.settings

/** Temas predefinidos (RF-LECT-005, ampliado el 2026-12-17). No hay colores personalizados sueltos. */
enum class ReaderTheme {
    // Temas de Atril (docs/08, identidad): una versión clara y otra de noche por paleta.
    INK, INK_NIGHT, WAX, WAX_NIGHT, WALNUT, WALNUT_NIGHT,

    // Más temas
    LIGHT, DARK, SEPIA, BLACK, CREAM, SLATE, GREEN, AMBER,
}

/** Letras que trae la app (RF-LECT-006; docs/08, M-24). ORIGINAL = la que define el libro. */
enum class ReaderFont { ORIGINAL, SERIF, SANS_SERIF, OPEN_DYSLEXIC, ACCESSIBLE_DFA, IA_WRITER_DUOSPACE, NEWSREADER }

/** Tamaño de la letra de la app (docs/08, M-41): multiplica al que se haya elegido en Android. */
enum class AppTextSize(val scale: Float) { SMALLEST(0.85f), SMALL(0.92f), NORMAL(1f), LARGE(1.15f), LARGEST(1.3f) }

/** Columnas en modo paginado: AUTO deja que Readium decida según el ancho (dos en horizontal o tablet). */
enum class ColumnMode { AUTO, ONE, TWO }

/** Orientación del lector (ajuste añadido el 2026-12-17). */
enum class ReaderOrientation { AUTO, PORTRAIT, LANDSCAPE }

/**
 * Ajustes del lector. Son globales: se aplican a todos los libros (RF-LECT-001, RF-LECT-010).
 * Los de texto (interlineado, espaciados, sangría, justificación, guionado) solo surten efecto con
 * [publisherStyles] = false; por eso, al cambiarlos, se desactivan los estilos del libro.
 */
data class ReaderSettings(
    // Texto
    val fontSize: Double = 1.0,
    /** Nombre de un [ReaderFont] o clave de [importedFonts]. */
    val font: String = ReaderFont.ORIGINAL.name,
    /** Las que ofrece el lector además de la del libro. Al principio, las cinco que había antes de poder fijarlas. */
    val pinnedFonts: Set<String> = (ReaderFont.entries - ReaderFont.ORIGINAL - ReaderFont.NEWSREADER).map { it.name }.toSet(),
    /** Letras del usuario: archivo dentro de la app → nombre que les puso. */
    val importedFonts: Map<String, String> = emptyMap(),
    val lineHeight: Double = 1.5,
    val paragraphSpacing: Double = 0.0,
    val paragraphIndent: Double = 1.0,
    val letterSpacing: Double = 0.0,
    val wordSpacing: Double = 0.0,
    val publisherStyles: Boolean = true,
    // Diseño. Los laterales se suman al margen interno de Readium (ver toEpubPreferences).
    val marginLeftDp: Int = 8,
    val marginRightDp: Int = 8,
    val marginTopDp: Int = 24,
    val marginBottomDp: Int = 24,
    val justify: Boolean = true,
    val hyphenate: Boolean = false,
    val columns: ColumnMode = ColumnMode.AUTO,
    // Pantalla
    val theme: ReaderTheme = ReaderTheme.INK,
    val scroll: Boolean = false,
    /** Parte del ancho, a cada lado, que pasa de página al tocarla en modo paginado; de 0.1 a 0.3 (docs/08, M-29). */
    val tapEdge: Double = 0.2,
    val orientation: ReaderOrientation = ReaderOrientation.AUTO,
    val keepScreenOn: Boolean = false,
    val distractionFree: Boolean = false,
    val volumeKeys: Boolean = false,
    /** Mover la barra de progreso del pie manteniéndola pulsada. */
    val progressScrubbing: Boolean = false,
    /** Letra de toda la app menos los libros; ORIGINAL es «De Atril», la combinación de siempre (docs/08, M-25). */
    val appFont: ReaderFont = ReaderFont.ORIGINAL,
    val appTextSize: AppTextSize = AppTextSize.NORMAL,
    /** En la barra de abajo, solo el nombre de la pestaña elegida; con letra grande siempre es así (docs/08, M-42). */
    val selectedTabNameOnly: Boolean = false,
    /** Clic de Android al tocar botones; vale para toda la app, como el tema. */
    val touchSounds: Boolean = true,
    /** Inicio manual del cronómetro, al abrir un libro y al escucharlo (docs/08, M-20). */
    val readingClockManual: Boolean = false,
    val listeningClockManual: Boolean = false,
    /** Un solo tiempo en el pie, leído más escuchado (docs/08, M-31). */
    val sumListening: Boolean = false,
    /** «Poner marca» entre las acciones del texto seleccionado (docs/08, M-3). */
    val markOnSelection: Boolean = true,
    // Voz (RF-TTS-002, RF-TTS-006)
    val ttsSpeed: Double = 1.0,
    val ttsPitch: Double = 1.0,
    /** Voz elegida por idioma ("es" → identificador del motor). Sin entrada: la predeterminada del motor. */
    val ttsVoices: Map<String, String> = emptyMap(),
    /** Voces fijadas, por identificador: las únicas que ofrece el lector (docs/08, M-7). */
    val pinnedVoices: Set<String> = emptySet(),
    /** Nombre puesto por el usuario a cada voz (docs/08, M-17). */
    val voiceNames: Map<String, String> = emptyMap(),
    /** El lector ofrece las voces fijadas de todos los idiomas, y no solo las del libro (docs/08, M-27). */
    val showAllPinned: Boolean = false,
    /** Últimos minutos escritos en «Otro tiempo…» del temporizador (docs/08, M-33). */
    val sleepMinutes: Int = 20,
) {
    /** Voces fijadas o con nombre: salen siempre, aunque ya no se ofrezcan (docs/08, S-5 y M-26). */
    val keptVoices: Set<String> get() = pinnedVoices + voiceNames.keys

    /** Aplica un cambio de texto que solo tiene efecto sin los estilos del libro. */
    fun withTextOverride(change: (ReaderSettings) -> ReaderSettings): ReaderSettings =
        change(this).copy(publisherStyles = false)

    /** Al dejar de fijar la letra elegida, vuelve la del libro: el lector ya no la ofrece. */
    fun withFontPinned(id: String, pinned: Boolean): ReaderSettings =
        if (pinned) copy(pinnedFonts = pinnedFonts + id) else copy(pinnedFonts = pinnedFonts - id, font = if (font == id) ReaderFont.ORIGINAL.name else font)

    fun withFontName(id: String, name: String): ReaderSettings = copy(importedFonts = importedFonts + (id to name.trim()))

    /** Quita una letra importada; si era la elegida, se sigue leyendo con [replacement]. */
    fun withoutFont(id: String, replacement: String): ReaderSettings =
        copy(font = if (font == id) replacement else font, pinnedFonts = pinnedFonts - id, importedFonts = importedFonts - id)

    /** Al dejar de fijar la voz elegida, vuelve a leer la del sistema: el lector ya no la ofrece. */
    fun withVoicePinned(id: String, pinned: Boolean): ReaderSettings =
        if (pinned) copy(pinnedVoices = pinnedVoices + id) else copy(pinnedVoices = pinnedVoices - id, ttsVoices = ttsVoices.filterValues { it != id })

    /** Sin nombre, la voz vuelve a llamarse por su número. */
    fun withVoiceName(id: String, name: String): ReaderSettings =
        copy(voiceNames = if (name.isBlank()) voiceNames - id else voiceNames + (id to name.trim()))
}
