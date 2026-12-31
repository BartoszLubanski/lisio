package pl.lisio.app.ui

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.resources.*

/**
 * Phrases that name the language of a course: the one it teaches (ADR-0012) or the one it is explained in (ADR-0015). Polish needs several
 * forms, so each one is its own string: name ("Angielski"), adverb ("po angielsku") and genitive ("angielskiego"). In English: "English",
 * "in English", "English".
 */
object LanguageNames {
    private class Forms(val name: StringResource, val adverb: StringResource, val genitive: StringResource)

    private val forms = mapOf(
        "en" to Forms(Res.string.lang_en_name, Res.string.lang_en_adverb, Res.string.lang_en_genitive),
        "es" to Forms(Res.string.lang_es_name, Res.string.lang_es_adverb, Res.string.lang_es_genitive),
        "de" to Forms(Res.string.lang_de_name, Res.string.lang_de_adverb, Res.string.lang_de_genitive),
        "fr" to Forms(Res.string.lang_fr_name, Res.string.lang_fr_adverb, Res.string.lang_fr_genitive),
        "pl" to Forms(Res.string.lang_pl_name, Res.string.lang_pl_adverb, Res.string.lang_pl_genitive),
    )

    /** "Mówię po polsku", "I speak English": in that language itself, so everybody finds their own. */
    @Composable fun iSpeak(code: String) = stringResource(if (code == AppLanguage.POLISH) Res.string.speak_pl else Res.string.speak_en)

    /** Languages with names in resources; both languages of every catalog course must be here. */
    val codes: Set<String> get() = forms.keys

    private fun of(code: String) = forms[code] ?: forms.getValue("en")

    @Composable fun name(code: String) = stringResource(of(code).name)

    @Composable fun adverb(code: String) = stringResource(of(code).adverb)

    @Composable fun genitive(code: String) = stringResource(of(code).genitive)
}
