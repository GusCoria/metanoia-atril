package io.github.guscoria.metanoiaatril.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Persistencia de [ReaderSettings] en DataStore (RF-LECT-009: los cambios se guardan). */
@Singleton
class ReaderSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<ReaderSettings> = dataStore.data.map { it.toReaderSettings() }.distinctUntilChanged()

    suspend fun update(transform: (ReaderSettings) -> ReaderSettings) {
        dataStore.edit { preferences -> preferences.write(transform(preferences.toReaderSettings())) }
    }

    private fun Preferences.toReaderSettings(): ReaderSettings {
        val d = ReaderSettings()
        val voices = this[TTS_VOICES]?.toPairs() ?: d.ttsVoices
        val imported = this[IMPORTED_FONTS]?.toPairs() ?: d.importedFonts
        return ReaderSettings(
            fontSize = this[FONT_SIZE] ?: d.fontSize,
            // Una letra que ya no existe vuelve a la del libro.
            font = this[FONT]?.takeIf { id -> id in imported || ReaderFont.entries.any { it.name == id } } ?: d.font,
            pinnedFonts = this[PINNED_FONTS] ?: d.pinnedFonts,
            importedFonts = imported,
            lineHeight = this[LINE_HEIGHT] ?: d.lineHeight,
            paragraphSpacing = this[PARAGRAPH_SPACING] ?: d.paragraphSpacing,
            paragraphIndent = this[PARAGRAPH_INDENT] ?: d.paragraphIndent,
            letterSpacing = this[LETTER_SPACING] ?: d.letterSpacing,
            wordSpacing = this[WORD_SPACING] ?: d.wordSpacing,
            publisherStyles = this[PUBLISHER_STYLES] ?: d.publisherStyles,
            marginLeftDp = this[MARGIN_LEFT] ?: d.marginLeftDp,
            marginRightDp = this[MARGIN_RIGHT] ?: d.marginRightDp,
            marginTopDp = this[MARGIN_TOP] ?: d.marginTopDp,
            marginBottomDp = this[MARGIN_BOTTOM] ?: d.marginBottomDp,
            justify = this[JUSTIFY] ?: d.justify,
            hyphenate = this[HYPHENATE] ?: d.hyphenate,
            columns = enumOrDefault(this[COLUMNS], d.columns),
            theme = enumOrDefault(this[THEME], d.theme),
            scroll = this[SCROLL] ?: d.scroll,
            tapEdge = this[TAP_EDGE] ?: d.tapEdge,
            orientation = enumOrDefault(this[ORIENTATION], d.orientation),
            keepScreenOn = this[KEEP_SCREEN_ON] ?: d.keepScreenOn,
            distractionFree = this[DISTRACTION_FREE] ?: d.distractionFree,
            volumeKeys = this[VOLUME_KEYS] ?: d.volumeKeys,
            progressScrubbing = this[PROGRESS_SCRUBBING] ?: d.progressScrubbing,
            appFont = enumOrDefault(this[APP_FONT], d.appFont),
            appTextSize = enumOrDefault(this[APP_TEXT_SIZE], d.appTextSize),
            selectedTabNameOnly = this[SELECTED_TAB_NAME_ONLY] ?: d.selectedTabNameOnly,
            touchSounds = this[TOUCH_SOUNDS] ?: d.touchSounds,
            readingClockManual = this[READING_CLOCK_MANUAL] ?: d.readingClockManual,
            listeningClockManual = this[LISTENING_CLOCK_MANUAL] ?: d.listeningClockManual,
            sumListening = this[SUM_LISTENING] ?: d.sumListening,
            markOnSelection = this[MARK_ON_SELECTION] ?: d.markOnSelection,
            ttsSpeed = this[TTS_SPEED] ?: d.ttsSpeed,
            ttsPitch = this[TTS_PITCH] ?: d.ttsPitch,
            ttsVoices = voices,
            // Hasta la 0.3.7 no había voces fijadas: al actualizar quedan fijadas las ya elegidas (docs/08, M-8).
            pinnedVoices = this[PINNED_VOICES] ?: voices.values.toSet(),
            voiceNames = this[VOICE_NAMES]?.toPairs() ?: d.voiceNames,
            showAllPinned = this[SHOW_ALL_PINNED] ?: d.showAllPinned,
            sleepMinutes = this[SLEEP_MINUTES] ?: d.sleepMinutes,
        )
    }

    private fun MutablePreferences.write(s: ReaderSettings) {
        this[FONT_SIZE] = s.fontSize
        this[FONT] = s.font
        this[PINNED_FONTS] = s.pinnedFonts
        this[IMPORTED_FONTS] = s.importedFonts.toStrings()
        this[LINE_HEIGHT] = s.lineHeight
        this[PARAGRAPH_SPACING] = s.paragraphSpacing
        this[PARAGRAPH_INDENT] = s.paragraphIndent
        this[LETTER_SPACING] = s.letterSpacing
        this[WORD_SPACING] = s.wordSpacing
        this[PUBLISHER_STYLES] = s.publisherStyles
        this[MARGIN_LEFT] = s.marginLeftDp
        this[MARGIN_RIGHT] = s.marginRightDp
        this[MARGIN_TOP] = s.marginTopDp
        this[MARGIN_BOTTOM] = s.marginBottomDp
        this[JUSTIFY] = s.justify
        this[HYPHENATE] = s.hyphenate
        this[COLUMNS] = s.columns.name
        this[THEME] = s.theme.name
        this[SCROLL] = s.scroll
        this[TAP_EDGE] = s.tapEdge
        this[ORIENTATION] = s.orientation.name
        this[KEEP_SCREEN_ON] = s.keepScreenOn
        this[DISTRACTION_FREE] = s.distractionFree
        this[VOLUME_KEYS] = s.volumeKeys
        this[PROGRESS_SCRUBBING] = s.progressScrubbing
        this[APP_FONT] = s.appFont.name
        this[APP_TEXT_SIZE] = s.appTextSize.name
        this[SELECTED_TAB_NAME_ONLY] = s.selectedTabNameOnly
        this[TOUCH_SOUNDS] = s.touchSounds
        this[READING_CLOCK_MANUAL] = s.readingClockManual
        this[LISTENING_CLOCK_MANUAL] = s.listeningClockManual
        this[SUM_LISTENING] = s.sumListening
        this[MARK_ON_SELECTION] = s.markOnSelection
        this[TTS_SPEED] = s.ttsSpeed
        this[TTS_PITCH] = s.ttsPitch
        this[TTS_VOICES] = s.ttsVoices.toStrings()
        this[PINNED_VOICES] = s.pinnedVoices
        this[VOICE_NAMES] = s.voiceNames.toStrings()
        this[SHOW_ALL_PINNED] = s.showAllPinned
        this[SLEEP_MINUTES] = s.sleepMinutes
    }

    private fun Set<String>.toPairs() = associate { it.substringBefore('=') to it.substringAfter('=') }

    private fun Map<String, String>.toStrings() = map { (key, value) -> "$key=$value" }.toSet()

    /** Un valor guardado que ya no existe (p. ej. un tema retirado) vuelve al predeterminado sin fallar. */
    private inline fun <reified E : Enum<E>> enumOrDefault(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    private companion object {
        val FONT_SIZE = doublePreferencesKey("reader_font_size")
        val FONT = stringPreferencesKey("reader_font")
        val PINNED_FONTS = stringSetPreferencesKey("reader_pinned_fonts")
        val IMPORTED_FONTS = stringSetPreferencesKey("reader_imported_fonts")
        val LINE_HEIGHT = doublePreferencesKey("reader_line_height")
        val PARAGRAPH_SPACING = doublePreferencesKey("reader_paragraph_spacing")
        val PARAGRAPH_INDENT = doublePreferencesKey("reader_paragraph_indent")
        val LETTER_SPACING = doublePreferencesKey("reader_letter_spacing")
        val WORD_SPACING = doublePreferencesKey("reader_word_spacing")
        val PUBLISHER_STYLES = booleanPreferencesKey("reader_publisher_styles")
        val MARGIN_LEFT = intPreferencesKey("reader_margin_left_dp")
        val MARGIN_RIGHT = intPreferencesKey("reader_margin_right_dp")
        val MARGIN_TOP = intPreferencesKey("reader_margin_top_dp")
        val MARGIN_BOTTOM = intPreferencesKey("reader_margin_bottom_dp")
        val JUSTIFY = booleanPreferencesKey("reader_justify")
        val HYPHENATE = booleanPreferencesKey("reader_hyphenate")
        val COLUMNS = stringPreferencesKey("reader_columns")
        val THEME = stringPreferencesKey("reader_theme")
        val SCROLL = booleanPreferencesKey("reader_scroll")
        val TAP_EDGE = doublePreferencesKey("reader_tap_edge")
        val ORIENTATION = stringPreferencesKey("reader_orientation")
        val KEEP_SCREEN_ON = booleanPreferencesKey("reader_keep_screen_on")
        val DISTRACTION_FREE = booleanPreferencesKey("reader_distraction_free")
        val VOLUME_KEYS = booleanPreferencesKey("reader_volume_keys")
        val PROGRESS_SCRUBBING = booleanPreferencesKey("reader_progress_scrubbing")
        val APP_FONT = stringPreferencesKey("app_font")
        val APP_TEXT_SIZE = stringPreferencesKey("app_text_size")
        val SELECTED_TAB_NAME_ONLY = booleanPreferencesKey("selected_tab_name_only")
        val TOUCH_SOUNDS = booleanPreferencesKey("touch_sounds")
        val READING_CLOCK_MANUAL = booleanPreferencesKey("reading_clock_manual")
        val LISTENING_CLOCK_MANUAL = booleanPreferencesKey("listening_clock_manual")
        val SUM_LISTENING = booleanPreferencesKey("sum_listening")
        val MARK_ON_SELECTION = booleanPreferencesKey("mark_on_selection")
        val TTS_SPEED = doublePreferencesKey("tts_speed")
        val TTS_PITCH = doublePreferencesKey("tts_pitch")
        val TTS_VOICES = stringSetPreferencesKey("tts_voices")
        val PINNED_VOICES = stringSetPreferencesKey("tts_pinned_voices")
        val VOICE_NAMES = stringSetPreferencesKey("tts_voice_names")
        val SHOW_ALL_PINNED = booleanPreferencesKey("tts_show_all_pinned")
        val SLEEP_MINUTES = intPreferencesKey("tts_sleep_minutes")
    }
}
