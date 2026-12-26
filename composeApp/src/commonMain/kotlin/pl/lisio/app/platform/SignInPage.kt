package pl.lisio.app.platform

/**
 * The form for signing in as a part of the web page (#214). Compose draws its text fields itself, so a browser and a password manager
 * do not see them. Also, letters typed quickly after Tab can still land in the field before: the start of a password in the address.
 */
interface SignInPage {
    /** Shows the form over the app, or changes what it says. What was typed stays. */
    fun show(form: SignInForm)
    fun hide()
}

/** Everything the form says and does. Texts come from the string resources, colours (`#rrggbb`) from the theme. */
class SignInForm(
    val title: String,
    val email: String,
    val password: String,
    /** Creating an account: a password manager then proposes a new password. */
    val create: Boolean,
    val showPassword: String,
    val hidePassword: String,
    /** The question about the age with what is sent where; only for a new account. */
    val age: String?,
    val note: String?,
    val submit: String,
    /** The way to the other version of the form; null = there is none. */
    val change: String?,
    val forgot: String,
    val close: String,
    val problem: String?,
    val notice: String?,
    val busy: Boolean,
    val dark: Boolean,
    /** Name of the colour in the style sheet of the page → value. */
    val colors: Map<String, String>,
    val onSubmit: (email: String, password: String, oldEnough: Boolean) -> kotlin.Unit,
    val onForgot: (email: String) -> kotlin.Unit,
    val onChange: () -> kotlin.Unit,
    val onClose: () -> kotlin.Unit,
)
