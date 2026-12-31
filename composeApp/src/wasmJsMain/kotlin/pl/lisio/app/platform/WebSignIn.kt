@file:OptIn(ExperimentalWasmJsInterop::class)

package pl.lisio.app.platform

import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Signing in with real fields (#214): a full-screen `<dialog>` made from the template in `index.html`. While it is open, the browser keeps
 * the keyboard and screen readers away from the app behind it.
 */
class WebSignIn(private val letters: () -> Float) : SignInPage {
    private var form: SignInForm? = null

    override fun show(form: SignInForm) {
        val first = this.form == null
        this.form = form
        if (first) {
            jsOpen(
                onSubmit = { email, password, oldEnough -> this.form?.onSubmit?.invoke(email, password, oldEnough) },
                onForgot = { this.form?.onForgot?.invoke(it) },
                onChange = { this.form?.onChange?.invoke() },
                onClose = { this.form?.onClose?.invoke() },
            )
        }
        jsUpdate(form.toJson())
    }

    override fun hide() {
        form = null
        jsClose()
    }

    private fun SignInForm.toJson() = buildJsonObject {
        putJsonObject("texts") {
            put("h1", title)
            put(".email", email)
            put(".password", password)
            put(".submit", submit)
            put(".forgot", forgot)
            optional(".age span", age)
            optional(".note", note)
            optional(".change", change)
            optional(".problem", problem)
            optional(".notice", notice)
        }
        putJsonObject("colors") { colors.forEach { (name, value) -> put(name, value) } }
        put("show", showPassword)
        put("hide", hidePassword)
        put("close", close)
        put("create", create)
        put("busy", busy)
        put("dark", dark)
        put("letters", 16 * letters())
    }.toString()

    private fun JsonObjectBuilder.optional(place: String, text: String?) = put(place, text.orEmpty())
}

/** Without a mouse the title gets the focus, otherwise the keyboard of a phone would cover half of the form at once. */
private fun jsOpen(
    onSubmit: (String, String, Boolean) -> kotlin.Unit,
    onForgot: (String) -> kotlin.Unit,
    onChange: () -> kotlin.Unit,
    onClose: () -> kotlin.Unit,
) {
    js(
        """{
        const page = document.getElementById('sign-in-form').content.firstElementChild.cloneNode(true);
        const find = name => page.querySelector(name), form = find('form'), password = form.elements.password;
        find('.close').addEventListener('click', () => onClose());
        find('.change').addEventListener('click', () => onChange());
        find('.forgot').addEventListener('click', () => onForgot(form.elements.email.value));
        find('.show').addEventListener('click', () => { password.type = password.type === 'password' ? 'text' : 'password'; page.lisioLabel() });
        form.addEventListener('submit', event => {
            event.preventDefault();
            password.type = 'password';
            page.lisioLabel();
            if (!find('.submit').disabled) onSubmit(form.elements.email.value, password.value, form.elements.age.checked);
        });
        page.addEventListener('cancel', event => event.preventDefault());
        document.body.appendChild(page);
        page.showModal();
        (matchMedia('(hover: hover) and (pointer: fine)').matches ? form.elements.email : find('h1')).focus();
    }""",
    )
}

private fun jsUpdate(json: String) {
    js(
        """{
        const page = document.getElementById('sign-in'), say = JSON.parse(json);
        if (!page) return;
        const form = page.querySelector('form'), password = form.elements.password;
        for (const place in say.texts) {
            const element = page.querySelector(place), text = say.texts[place];
            if (element.textContent !== text) element.textContent = text;
            (place === '.age span' ? element.parentElement : element).hidden = !text;
        }
        for (const name in say.colors) page.style.setProperty('--' + name, say.colors[name]);
        page.style.colorScheme = say.dark ? 'dark' : 'light';
        page.style.fontSize = say.letters + 'px';
        page.lisioLabel = () => { page.querySelector('.show').textContent = password.type === 'password' ? say.show : say.hide };
        page.lisioLabel();
        page.querySelector('.close').setAttribute('aria-label', say.close);
        password.autocomplete = say.create ? 'new-password' : 'current-password';
        for (const button of form.querySelectorAll('button')) button.disabled = say.busy;
        form.setAttribute('aria-busy', say.busy);
    }""",
    )
}

private fun jsClose() {
    js("{ const page = document.getElementById('sign-in'); if (page) { page.close(); page.remove() } }")
}
