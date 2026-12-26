package pl.lisio.app.ui

import org.jetbrains.compose.resources.StringResource
import pl.lisio.app.logic.LanguageProfile
import pl.lisio.app.logic.MistakeType
import pl.lisio.app.logic.SpanishProfile
import pl.lisio.app.resources.*

/** Name of the mistake type, shown when it keeps coming back. */
internal val MistakeType.title: StringResource get() = when (this) {
    MistakeType.ARTICLE_MISSING -> Res.string.mistake_article_missing
    MistakeType.ARTICLE_EXTRA -> Res.string.mistake_article_extra
    MistakeType.ORDER -> Res.string.mistake_order
    MistakeType.PREPOSITION -> Res.string.mistake_preposition
    MistakeType.THIRD_PERSON -> Res.string.mistake_third_person
    MistakeType.BARE_VERB -> Res.string.mistake_bare_verb
    MistakeType.TO_MISSING -> Res.string.mistake_to_missing
    MistakeType.DO_MISSING -> Res.string.mistake_do_missing
    MistakeType.BE_FORM -> Res.string.mistake_be_form
    MistakeType.AGE -> Res.string.mistake_age
    MistakeType.SUBJECT_MISSING -> Res.string.mistake_subject_missing
    MistakeType.PLURAL -> Res.string.mistake_plural
    MistakeType.OBJECT_PRONOUN -> Res.string.mistake_object_pronoun
    MistakeType.SER_ESTAR -> Res.string.mistake_ser_estar
    MistakeType.HAY_ESTAR -> Res.string.mistake_hay_estar
    MistakeType.TENER -> Res.string.mistake_tener
    MistakeType.CONTRACTION -> Res.string.mistake_contraction
    MistakeType.REFLEXIVE -> Res.string.mistake_reflexive
    MistakeType.GENDER -> Res.string.mistake_gender
    MistakeType.VERB_NUMBER -> Res.string.mistake_verb_number
    MistakeType.SIE -> Res.string.mistake_sie
    MistakeType.ACCUSATIVE -> Res.string.mistake_accusative
    MistakeType.GENITIVE -> Res.string.mistake_genitive
    MistakeType.INSTRUMENTAL -> Res.string.mistake_instrumental
    MistakeType.PERSON -> Res.string.mistake_person
    MistakeType.AGREEMENT -> Res.string.mistake_agreement
}

/** One-sentence explanation of the mistake type. */
internal fun mistakeTip(type: MistakeType, lang: LanguageProfile): UiText = when (type) {
    MistakeType.ARTICLE_MISSING -> text(Res.string.mistake_article_missing_tip, if (lang == SpanishProfile) "un, la" else "a, the")
    MistakeType.ARTICLE_EXTRA -> text(Res.string.mistake_article_extra_tip)
    MistakeType.ORDER -> text(Res.string.mistake_order_tip)
    MistakeType.PREPOSITION -> text(Res.string.mistake_preposition_tip)
    MistakeType.THIRD_PERSON -> text(Res.string.mistake_third_person_tip)
    MistakeType.BARE_VERB -> text(Res.string.mistake_bare_verb_tip)
    MistakeType.TO_MISSING -> text(Res.string.mistake_to_missing_tip)
    MistakeType.DO_MISSING -> text(Res.string.mistake_do_missing_tip)
    MistakeType.BE_FORM -> text(Res.string.mistake_be_form_tip)
    MistakeType.AGE -> text(Res.string.mistake_age_tip)
    MistakeType.SUBJECT_MISSING -> text(Res.string.mistake_subject_missing_tip)
    MistakeType.PLURAL -> text(Res.string.mistake_plural_tip)
    MistakeType.OBJECT_PRONOUN -> text(Res.string.mistake_object_pronoun_tip)
    MistakeType.SER_ESTAR -> text(Res.string.mistake_ser_estar_tip)
    MistakeType.HAY_ESTAR -> text(Res.string.mistake_hay_estar_tip)
    MistakeType.TENER -> text(Res.string.mistake_tener_tip)
    MistakeType.CONTRACTION -> text(Res.string.mistake_contraction_tip)
    MistakeType.REFLEXIVE -> text(Res.string.mistake_reflexive_tip)
    MistakeType.GENDER -> text(Res.string.mistake_gender_tip)
    MistakeType.VERB_NUMBER -> text(Res.string.mistake_verb_number_tip)
    MistakeType.SIE -> text(Res.string.mistake_sie_tip)
    MistakeType.ACCUSATIVE -> text(Res.string.mistake_accusative_tip)
    MistakeType.GENITIVE -> text(Res.string.mistake_genitive_tip)
    MistakeType.INSTRUMENTAL -> text(Res.string.mistake_instrumental_tip)
    MistakeType.PERSON -> text(Res.string.mistake_person_tip)
    MistakeType.AGREEMENT -> text(Res.string.mistake_agreement_tip)
}
