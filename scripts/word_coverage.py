"""Checks the extra sentences of a course (#117): only taught words, and every word in enough different sentences.

    python scripts/word_coverage.py            report problems, exit code 1 if there are any
    python scripts/word_coverage.py --list     also print the words below the goal, by unit
    python scripts/word_coverage.py --write    save which taught words each extra sentence contains ("w": {word id: form})

A word form counts as taught in a unit when it appears in the word list, sentences, story or grammar examples of this
unit or an earlier one, also in the levels below; regular forms (cats, works, working, worked) count from the unit that teaches the rule. A word is counted in every form it has in the course ("go", "goes", "went").
Polish has too many endings for rules: the forms of a word are listed next to it ("forms": ["kawę", "kawy", "kawą"]), and a form counts as taught
only when the learner has already seen it in a lesson.
"""
import json
import re
import sys
from pathlib import Path

GOAL = 3
FILES = Path(__file__).resolve().parent.parent / "composeApp/src/commonMain/composeResources/files"

IRREGULAR = {
    "en": {
        "be": "am is are was were", "am": "'m", "is": "'s", "are": "'re", "go": "goes went going", "have": "has had having", "do": "does did doing",
        "see": "saw", "eat": "ate", "drink": "drank", "buy": "bought", "come": "came", "take": "took", "make": "made", "meet": "met",
        "give": "gave", "find": "found", "get up": "gets up|got up", "wake up": "wakes up|woke up", "write": "wrote", "read": "read", "sleep": "slept",
        "swim": "swam", "run": "ran", "sing": "sang", "tell": "told", "say": "said", "know": "knew", "think": "thought", "wear": "wore",
        "pay": "paid", "teach": "taught", "leave": "left", "lose": "lost", "feel": "felt", "drive": "drove", "speak": "spoke", "child": "children",
        "man": "men", "woman": "women", "person": "people", "tooth": "teeth", "foot": "feet", "good": "better best", "bad": "worse worst",
        "fall": "fell fallen", "bite": "bit bitten", "win": "won", "hide": "hid hidden", "choose": "chose chosen", "lend": "lent", "mean": "meant",
        "fly": "flew flown", "steal": "stole stolen", "catch": "caught", "build": "built", "spend": "spent", "become": "became", "burn": "burnt",
        "grow up": "grew up|grown up", "wolf": "wolves", "get": "got",
    },
    "es": {
        "despertarse": "me despierto|te despiertas|se despierta", "levantarse": "me levanto|te levantas|se levanta",
        "lavarse": "me lavo|te lavas|se lava|lávate", "comer": "como|comes|come|comen", "beber": "bebo|bebes|bebe", "ir": "voy|vas|va|vamos",
        "trabajar": "trabajo|trabajas|trabaja", "dormir": "duermo|duermes|duerme", "leer": "leo|lees|lee", "ver la tele": "veo la tele|ves la tele|ve la tele",
        "jugar": "juego|juegas|juega", "nadar": "nado|nadas|nada", "bailar": "bailo|bailas|baila", "cantar": "canto|cantas|canta|cantan",
        "dibujar": "dibujo|dibujas|dibuja", "comprar": "compro|compras|compra|comprando", "pagar": "pago|pagas|paga",
        "tener hambre": "tengo hambre|tienes hambre|tiene hambre", "tener sed": "tengo sed|tengo mucha sed|tienes sed|tiene sed",
        "tener miedo": "tengo miedo|tienes miedo|tiene miedo",
    },
}


# the same form with another meaning or role than the taught word: never asked for
OTHER_SENSE = {
    "en.w.do": r"^(?!.*do the housework)", "en.w.go": r"\bgoing\b", "en.w.open": r"\bis open\b",
    "en.w.play": r"playing with", "en.w.about": r"excited about",
    "en.w.left": r"(?i)^(?!.*\b(turn|go|the) left\b)", "en.w.right": r"\bright (skills|size|answer)\b", "en.w.glass": r"\bglasses\b(?! of)|recycle glass",
    "en.w.iron": r"\b(the|your) iron\b", "en.w.cook": r"(?i)^(?!.*\b(a|the|good) cook\b)", "en.w.book": r"\bbooked\b|\bbook a\b",
    "en.w.stop": r"\bthe stop\b", "en.w.take-off": r"(?i)\b(take|took) off (his|her|my|your)\b", "en.w.miss": r"\bmissed the\b", "en.w.light": r"\blights\b|\bthe light\b",
    "en.w.cleaner": r"\bwill be cleaner\b", "en.w.back": r"\b(money|came|come|went|go|get|got) back\b", "en.w.meet": r"\b(a|the) meeting\b",
    "en.w.clean": r"\b(is|are|a|so|very) clean\b|\bclean air\b", "en.w.use": r"\bused to\b", "en.w.so": r"^(?!.*, so\b)",
    "en.w.like": r"\b(looks?|looked) like\b|'d like\b|\bWould \w+ like\b", "en.w.there": r"(?i)\bthere (is|are|was|were|will|might)\b|(^|, )(is|are|was|were|isn't) there\b",
    "en.w.have": r"(?i)have lunch|\b(have|has|had)(n't)? (to|just|already|never|ever|been|had|known|found|sent|seen|made|read|quit|lost|won|put|(?!red\b)\w+ed)\b|\b(have|has) (you|he|she|it|we|they) (already |ever )?\w+ed\b",
    # la mañana / mañana, la tarde / tarde, el juego / juego: the article or the preposition tells them apart
    "es.w.manana": r"(?i)\blas? mañanas?\b", "es.w.la-manana": r"(?i)^(?!.*\blas? mañanas?\b)",
    "es.w.tarde": r"(?i)\b(las?|esta|buenas) tardes?\b", "es.w.la-tarde": r"(?i)^(?!.*\b(las?|esta|buenas) tardes?\b)",
    "es.w.el-juego": r"(?i)\bjuego al?\b", "es.w.jugar": r"(?i)\b(un|este|el) juego\b",
    "es.w.tener": r"(?i)\b(hambre|sed|miedo|que)\b", "es.w.hacer": r"(?i)\bhace (\w+ )?(frío|calor|sol|viento|tiempo)\b", "es.w.dar": r"\bde comer\b", "es.w.poner": r"(?i)\b[mts]e p",
    "es.w.llamar": r"(?i)\b(me llamo|te llamas|se llaman?|nos llamamos)\b",
    # nouns that look like a form of a verb: el trabajo / yo trabajo, el recuerdo / yo recuerdo, el río / me río; para (for) / para (stops)
    "es.w.el-trabajo": r"(?i)\btrabaja\w*\b", "es.w.trabajar": r"(?i)\b(el|al|del|mi|tu|su|un|este|de) trabajo\b",
    "es.w.recordar": r"(?i)\bun recuerdo\b", "es.w.reirse": r"(?i)\b(el|del) río\b", "es.w.parar": r"(?i)\bpara\b",
    "es.w.descansar": r"(?i)\b(un|el) descanso\b", "es.w.la-parada": r"(?i)\bparado\b",
}


WHOLE = r"(?<![\w'])%s(?!\w|'t)"  # a whole word: no "clock" in "o'clock", no "won" in "won't"


def tokens(text):
    return [t.strip("'") for t in re.findall(r"[\w']+", text.lower().replace("’", "'"))]


def listed(word):
    """Forms written in the content, because no rule gives them."""
    return {f.lower() for f in word.get("forms", [])}


def forms(word, lang):
    """Forms of a word or phrase that count as the same word."""
    w = word.lower().strip(" .!?¿¡…")
    out = {w}
    if lang == "en":
        w = re.sub(r"^(to|a|an|the) (?=\S)", "", w)
        out.add(w)
        extra = IRREGULAR["en"].get(w, "")
        out |= set(extra.split("|") if "|" in extra else extra.split())
        head, _, tail = w.partition(" ")
        tail = f" {tail}" if tail else ""
        for v in {head} | set(IRREGULAR["en"].get(head, "").split() if tail else []):
            y = v[:-1] if v.endswith("y") else None
            # only spellings that the rules allow: "win" has no form "wind" and "hat" no form "hates"
            out |= {v + tail, v + "s" + tail, v + "ing" + tail, v + v[-1] + "ing" + tail, v + v[-1] + "ed" + tail, v + ("d" if v.endswith("e") else "ed") + tail}
            if re.search(r"(s|x|z|ch|sh|o)$", v):
                out.add(v + "es" + tail)
            if v.endswith("e"):
                out.add(v[:-1] + "ing" + tail)
            if y:
                out |= {y + "ies" + tail, y + "ied" + tail}
        if tail:
            out |= {w + "s", w + "es"}
    elif lang == "es":
        w = re.sub(r"^(el|la|los|las|un|una|unos|unas) (?=\S)", "", w)
        out |= {w, w + "s", w + "es"} | {x for x in IRREGULAR["es"].get(word.lower(), "").split("|")}
        if w.endswith("z"):
            out.add(w[:-1] + "ces")
        if w[-1:] in "oa":
            out |= {w[:-1] + e for e in ("o", "a", "os", "as")}
        if re.search(r"[áéíóú]n$", w):
            out.add(w[:-2] + dict(zip("áéíóú", "aeiou"))[w[-2]] + "nes")
    return {f for f in out if f}


def contains(text, form):
    text = text.lower().replace("’", "'")
    return form in text and re.search(WHOLE % re.escape(form), text) is not None  # the first test is much faster


def texts(unit):
    """Sentences the learner meets in this unit."""
    out = [s["text"] for s in unit["sent"]] + [l["text"] for l in unit["story"]["lines"]]
    out += [w["ex"]["text"] for w in unit["words"] if w.get("ex")]
    return out + [s["text"] for s in unit.get("more", [])]


def taught(unit):
    out = [w["text"] for w in unit["words"]] + [a for w in unit["words"] for a in w.get("alts", [])]
    out += texts({**unit, "more": []})
    out += [e["text"] for c in unit["gram"]["cards"] for e in c.get("ex", [])]
    return {t for x in out for t in tokens(x)}


def regular(token, known, unit):
    """A regular form of a taught word, once the rule itself has been taught (English; see the unit topics, A2 starts at 49)."""
    def base(end, *swaps):
        if not token.endswith(end):
            return False
        stem = token[:-len(end)]
        doubled = [stem[:-1]] if stem[-2:-1] == stem[-1:] else []
        return any(b in known for b in [stem, *doubled, *(stem + y for y in swaps)])
    plural = base("s") or base("es") or base("ies", "y")
    return (
        (unit >= 6 and base("'s")) or (unit >= 3 and plural)
        or (unit >= 15 and (base("ing", "e") or token + "ing" in known or token[:-1] + "ing" in known))
        or (unit >= 10 and token.endswith("'d") and token[:-2] in known)
        or (unit >= 45 and (base("er") or base("r")))
        or (unit >= 47 and (base("ed") or base("d") or base("ied", "y")))
        or (unit >= 85 and (base("est") or base("st") or base("iest", "y")))
        or (unit >= 88 and (base("ly") or base("ily", "y")))
    )


def is_regular(token, known, unit, lang):
    return {"en": regular, "es": regular_es}.get(lang, lambda *_: False)(token, known, unit)


def regular_es(token, known, unit):
    """Plurals (unit 7) and gender of adjectives (unit 4)."""
    singular = {token} | ({token[:-1]} if token.endswith("s") else set()) | ({token[:-2]} if token.endswith("es") else set())
    return unit >= 4 and any(b in known or b[:-1] + {"a": "o", "o": "a"}.get(b[-1:], "-") in known for b in singular)


def report(course, lang, show, below=()):
    """[below] = the units of the levels below: their words are taught, but only the units of this course are checked."""
    problems = 0
    known = set().union(*(taught(u) for u in below))
    done = len(below)
    names = {t for u in [*below, *course["units"]] for s in u["story"]["who"] for t in tokens(s["name"])}
    for n, u in enumerate(course["units"], 1):
        known |= taught(u)
        for s in u.get("more", []):
            for t in tokens(s["text"]):
                if t not in known and t not in names and not is_regular(t, known, done + n, lang):
                    problems += 1
                    print(f"{lang} unit {n}: '{t}' is not taught yet: {s['text']}")
    starts = [n for n, u in enumerate(course["units"], 1) if n == 1 or u.get("sec")] + [len(course["units"]) + 1]
    for i, task in enumerate(course.get("tasks", [])):
        end = starts[i + 1] - 1
        known = set().union(*(taught(u) for u in [*below, *course["units"][:end]])) | names | set(tokens(task["name"]))
        for s in [task["end"]] + [x for turn in task["turns"] for x in (turn["line"], turn["model"])]:
            for t in tokens(s):
                if t not in known and not is_regular(t, known, done + end, lang):
                    problems += 1
                    print(f"{lang} situation {task['id']}: '{t}' is not taught yet: {s}")
    corpus = [(n, t) for n, u in enumerate(course["units"], 1) for t in dict.fromkeys(texts(u))]
    low = 0
    for n, u in enumerate(course["units"], 1):
        for w in u["words"]:
            fs = set().union(*(forms(x, lang) for x in [w["text"]] + w.get("alts", [])), listed(w))
            found = {t.lower() for _, t in corpus if any(contains(t, f) for f in fs)}
            if len(found) < GOAL:
                low += 1
                if show:
                    print(f"{lang} {n:2} {w['text']} ({w['translation']}): {len(found)}")
    print(f"{lang}: {len(corpus)} sentences, {low} words in fewer than {GOAL}, {problems} untaught words")
    return problems, low


def link_words(course, lang, below=()):
    """Fills "w" of the extra sentences: the app uses it to ask for a word inside a new sentence."""
    words = {w["id"]: (w["text"], forms(w["text"], lang) | listed(w)) for u in below for w in u["words"]}
    for u in course["units"]:
        for w in u["words"]:
            words.setdefault(w["id"], (w["text"], forms(w["text"], lang) | listed(w)))
        for s in u.get("more", []):
            found = {}
            for key, (_, fs) in words.items():
                if key in OTHER_SENSE and re.search(OTHER_SENSE[key], s["text"]):
                    continue
                hits = [f for f in fs if not f.startswith("'") and contains(s["text"], f)]
                if hits:
                    form = max(hits, key=len)
                    if len(re.findall(WHOLE % re.escape(form), s["text"].lower().replace("’", "'"))) == 1:
                        found[key] = form
            # "single room" and not also "room"
            s["w"] = {k: v for k, v in found.items() if not any(v != o and contains(o, v) for o in found.values())}


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    failed = 0
    below = {}  # course: units of the levels already read, the files come in the order of the levels
    for path in sorted(FILES.glob("*-??.json")):
        if path.stem.startswith("plan-"):  # topics of a planned course, no lessons yet
            continue
        course = json.loads(path.read_text(encoding="utf-8"))
        code = path.stem.rsplit("-", 1)[0]  # "en", or "pl-en" for Polish explained in English
        lang = code[:2]
        earlier = below.setdefault(code, [])
        if "--write" in sys.argv:
            link_words(course, lang, earlier)
            path.write_text(json.dumps(course, ensure_ascii=False, separators=(",", ":")), encoding="utf-8", newline="")
        problems, low = report(course, lang, "--list" in sys.argv, earlier)
        failed += problems + (low if any(u.get("more") for u in course["units"]) else 0)
        earlier += course["units"]
    sys.exit(1 if failed else 0)
