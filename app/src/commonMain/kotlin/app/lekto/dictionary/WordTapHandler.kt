package app.lekto.dictionary

import app.lekto.core.dictionary.DictionaryUnavailable
import app.lekto.core.dictionary.WordLookup
import app.lekto.reader.WordTap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The tap handler for a word: resolve it with the dictionary on a background
 * dispatcher, or report the offline dictionary unavailable when none is wired.
 * The tapped word is carried back so the panel knows the word it is showing, its
 * context sentence and the reader can keep it highlighted behind the panel
 * (issues #19 and #22).
 *
 * It lives in the dictionary package (issue #392): it resolves a [WordLookup],
 * which is that package's concept, and the reader is one of its callers.
 */
@Suppress("LongParameterList") // The services, the dispatcher, the scope, the language and the answer are independent.
internal fun wordTapHandler(
    dictionary: DictionaryServices?,
    dispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
    translationLanguage: String?,
    onLookup: (WordTap, WordLookup) -> Unit,
): (WordTap) -> Unit = { tap ->
    if (dictionary == null) {
        onLookup(tap, WordLookup.Unavailable(DictionaryUnavailable.NotInstalled))
    } else {
        // The pair is resolved on the caller's (UI) thread, so the services'
        // per-pair installer cache is only ever written from one thread; only the
        // blocking query moves off it (docs/development.md, "Deterministic seams").
        val lookup = dictionary.lookup(tap.token.key.language, translationLanguage)
        scope.launch {
            onLookup(tap, withContext(dispatcher) { lookup.lookup(tap.token.surface, tap.token.key.language) })
        }
    }
}
