package pl.lisio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import pl.lisio.app.account.AuthException
import pl.lisio.app.account.AuthProblem
import pl.lisio.app.account.AuthRepository
import pl.lisio.app.platform.Accounts
import pl.lisio.app.platform.PlatformBackHandler
import pl.lisio.app.platform.SignInForm
import pl.lisio.app.resources.*
import pl.lisio.app.sync.Sync
import pl.lisio.app.sync.SyncException
import pl.lisio.app.sync.SyncStatus

private const val MIN_PASSWORD = 8

/** Below this age a parent would have to agree (GDPR in Poland). */
private const val MIN_AGE = 16

private val AuthProblem.message: StringResource get() = when (this) {
    AuthProblem.EMAIL_TAKEN -> Res.string.account_error_email_taken
    AuthProblem.WRONG_LOGIN -> Res.string.account_error_wrong_login
    AuthProblem.BAD_EMAIL -> Res.string.account_error_bad_email
    AuthProblem.WEAK_PASSWORD -> Res.string.account_error_weak_password
    AuthProblem.TOO_MANY_ATTEMPTS -> Res.string.account_error_too_many
    AuthProblem.NO_CONNECTION -> Res.string.account_error_no_connection
    AuthProblem.SIGNED_OUT -> Res.string.account_error_signed_out
    AuthProblem.SWITCHED_OFF -> Res.string.account_error_switched_off
    AuthProblem.UNKNOWN -> Res.string.account_error_unknown
}

/** One request at a time: [busy] while it runs, [error] when it did not work. */
private class Request(private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<StringResource?>(null)

    fun run(action: suspend () -> kotlin.Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                action()
            } catch (e: AuthException) {
                error = e.problem.message
            } catch (_: SyncException) {
                error = AuthProblem.UNKNOWN.message
            } finally {
                busy = false
            }
        }
    }
}

@Composable
private fun rememberRequest(): Request {
    val scope = rememberCoroutineScope()
    return remember { Request(scope) }
}

/** The account in the profile: an offer, or who is signed in. */
@Composable
internal fun AccountCard(app: AppController, auth: AuthRepository) = SectionCard {
    val account = auth.account
    var deleting by remember { mutableStateOf(false) }
    Text(
        stringResource(Res.string.account_title),
        fontWeight = FontWeight.Black,
        fontSize = 17.sp,
        modifier = Modifier.padding(bottom = 6.dp),
    )
    if (account == null && app.platform.accounts == Accounts.SIGN_IN) {
        Text(stringResource(Res.string.account_offer_sign_in), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        GhostBtn(stringResource(Res.string.account_sign_in), Modifier.fillMaxWidth()) { app.nav.open(Screen.SignIn(create = false)) }
    } else if (account == null) {
        Text(stringResource(Res.string.account_offer), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        Btn3D(stringResource(Res.string.account_create), Modifier.fillMaxWidth()) { app.nav.open(Screen.SignIn(create = true)) }
        Spacer(Modifier.height(8.dp))
        GhostBtn(stringResource(Res.string.account_have_one), Modifier.fillMaxWidth()) { app.nav.open(Screen.SignIn(create = false)) }
    } else {
        Text(stringResource(Res.string.account_signed_in_as), color = C.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(account.email, fontWeight = FontWeight.ExtraBold)
        app.sync?.let { SavedOnAccount(it.status, it) }
        Spacer(Modifier.height(12.dp))
        GhostBtn(stringResource(Res.string.account_sign_out), Modifier.fillMaxWidth()) {
            auth.signOut()
            app.showToast(text(Res.string.account_signed_out))
        }
        Spacer(Modifier.height(8.dp))
        GhostBtn(stringResource(Res.string.account_delete), Modifier.fillMaxWidth()) { deleting = true }
        PlatformBackHandler(enabled = deleting) { deleting = false }
        if (deleting) DeleteAccount(app, auth) { deleting = false }
    }
}

private val SyncStatus.message: StringResource get() = when (this) {
    SyncStatus.WAITING -> Res.string.sync_waiting
    SyncStatus.WORKING -> Res.string.sync_working
    SyncStatus.DONE -> Res.string.sync_done
    SyncStatus.OFFLINE -> Res.string.sync_offline
    SyncStatus.UPDATE_APP -> Res.string.sync_update_app
    SyncStatus.OTHER_ACCOUNT -> Res.string.sync_other_account
    SyncStatus.FAILED -> Res.string.sync_failed
}

/** Whether the progress is on the account, and what the learner can do when it is not (#213). */
@Composable
internal fun SavedOnAccount(status: SyncStatus, sync: Sync) {
    Text(
        stringResource(status.message),
        Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = if (status == SyncStatus.DONE) C.OkText else C.Muted,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )
    if (status == SyncStatus.OFFLINE || status == SyncStatus.FAILED) {
        Spacer(Modifier.height(12.dp))
        GhostBtn(stringResource(Res.string.sync_again), Modifier.fillMaxWidth()) { sync.request() }
    }
    if (status == SyncStatus.OTHER_ACCOUNT) {
        Spacer(Modifier.height(12.dp))
        Btn3D(stringResource(Res.string.sync_other_join), Modifier.fillMaxWidth()) { sync.useProgress(join = true) }
        Spacer(Modifier.height(8.dp))
        GhostBtn(stringResource(Res.string.sync_other_remove), Modifier.fillMaxWidth()) { sync.useProgress(join = false) }
    }
}

@Composable
private fun DeleteAccount(app: AppController, auth: AuthRepository, onClose: () -> kotlin.Unit) {
    var password by remember { mutableStateOf("") }
    val request = rememberRequest()
    fun delete() {
        if (password.isEmpty()) {
            request.error = Res.string.account_error_no_password
        } else {
            request.run {
                auth.delete(password) { app.sync?.erase() }
                onClose()
                app.showToast(text(Res.string.account_deleted))
            }
        }
    }
    AlertDialog(
        onDismissRequest = { if (!request.busy) onClose() },
        title = { Text(stringResource(Res.string.account_delete_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(Res.string.account_delete_text), Modifier.padding(bottom = 12.dp))
                PasswordField(password, { password = it }, stringResource(Res.string.account_password), ContentType.Password, ::delete)
                Problem(
                    request.error.let { if (it == Res.string.account_error_wrong_login) Res.string.account_error_wrong_password else it },
                ) // the address is known here
            }
        },
        confirmButton = {
            TextButton(::delete, enabled = !request.busy) {
                Text(stringResource(if (request.busy) Res.string.account_wait else Res.string.account_delete), color = C.BadText)
            }
        },
        dismissButton = {
            TextButton(onClose, enabled = !request.busy) {
                Text(stringResource(Res.string.common_cancel), color = C.PrimaryText)
            }
        },
    )
}

/** Creates an account ([create]) or signs in to an existing one. */
@Composable
fun SignInScreen(app: AppController, create: Boolean) {
    val auth = app.auth ?: return
    val mayCreate = app.platform.accounts == Accounts.ALL
    var email by remember { mutableStateOf("") } // stays when the learner changes between the two versions of the screen
    var password by remember { mutableStateOf("") }
    var oldEnough by remember { mutableStateOf(false) }
    var linkSent by remember { mutableStateOf(false) }
    val request = rememberRequest()

    fun ready(problem: StringResource?) = (problem == null).also { if (!it) request.error = problem }
    fun emailProblem() = Res.string.account_error_bad_email.takeUnless { '@' in email.trim().drop(1).dropLast(1) }
    fun change() {
        request.error = null
        linkSent = false
        app.nav.start(Screen.SignIn(!create))
    }
    fun forgot() {
        if (ready(emailProblem())) {
            request.run {
                linkSent = false
                auth.resetPassword(email)
                linkSent = true
            }
        }
    }

    fun submit() {
        linkSent = false
        val problem = emailProblem() ?: when {
            password.isEmpty() -> Res.string.account_error_no_password
            create && password.length < MIN_PASSWORD -> Res.string.account_error_weak_password
            create && !oldEnough -> Res.string.account_error_age
            else -> null
        }
        if (ready(problem)) {
            request.run {
                if (create) auth.signUp(email, password) else auth.signIn(email, password)
                app.sync?.request()
                app.goHome()
                app.showToast(text(if (create) Res.string.account_created else Res.string.account_welcome))
            }
        }
    }

    app.platform.signInPage?.let { page ->
        val form = SignInForm(
            title = stringResource(if (create) Res.string.account_create else Res.string.account_sign_in),
            email = stringResource(Res.string.account_email),
            password = if (create) {
                stringResource(Res.string.account_password_new, MIN_PASSWORD)
            } else {
                stringResource(Res.string.account_password)
            },
            create = create,
            showPassword = stringResource(Res.string.account_password_show),
            hidePassword = stringResource(Res.string.account_password_hide),
            age = if (create) stringResource(Res.string.account_age, MIN_AGE) else null,
            note = if (create) stringResource(Res.string.account_what_is_sent) else null,
            submit = stringResource(
                if (request.busy) {
                    Res.string.account_wait
                } else if (create) {
                    Res.string.account_create
                } else {
                    Res.string.account_sign_in
                },
            ),
            change = if (create) {
                stringResource(Res.string.account_have_one)
            } else if (mayCreate) {
                stringResource(Res.string.account_have_none)
            } else {
                null
            },
            forgot = stringResource(Res.string.account_forgot),
            close = stringResource(Res.string.cd_close),
            problem = request.error?.let { stringResource(it) },
            notice = if (linkSent) stringResource(Res.string.account_reset_sent) else null,
            busy = request.busy,
            dark = C.IsDark,
            colors = mapOf(
                "ground" to C.Ground, "text" to C.Text, "muted" to C.Muted, "line" to C.Line, "primary" to C.Primary,
                "primary-dark" to C.PrimaryDark,
                "link" to C.PrimaryText, "bad" to C.BadText, "ok" to C.OkText,
            ).mapValues { (_, color) -> color.hex() },
            onSubmit = { e, p, old ->
                email = e
                password = p
                oldEnough = old
                submit()
            },
            onForgot = {
                email = it
                forgot()
            },
            onChange = ::change,
            onClose = { app.back() },
        )
        SideEffect { page.show(form) }
        DisposableEffect(page) { onDispose { page.hide() } }
        Box(Modifier.fillMaxSize().background(C.Ground))
        return
    }

    Column(Modifier.fillMaxSize().background(C.Ground).safeDrawingPadding().imePadding()) {
        ScreenHeader(stringResource(if (create) Res.string.account_create else Res.string.account_sign_in)) { app.back() }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)) {
            OutlinedTextField(
                email,
                { email = it },
                Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress + ContentType.Username },
                label = { Text(stringResource(Res.string.account_email)) },
                singleLine = true,
                shape = FieldShape,
                colors = fieldColors(),
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
            )
            Spacer(Modifier.height(10.dp))
            PasswordField(
                password,
                { password = it },
                if (create) stringResource(Res.string.account_password_new, MIN_PASSWORD) else stringResource(Res.string.account_password),
                if (create) ContentType.NewPassword else ContentType.Password,
                ::submit,
            )
            if (create) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(oldEnough, role = Role.Checkbox) { oldEnough = it },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        oldEnough,
                        null,
                        Modifier.padding(end = 10.dp),
                        colors = CheckboxDefaults.colors(checkedColor = C.Primary, uncheckedColor = C.Muted),
                    )
                    Text(stringResource(Res.string.account_age, MIN_AGE), fontWeight = FontWeight.Bold)
                }
                Text(
                    stringResource(Res.string.account_what_is_sent),
                    color = C.Muted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            Problem(request.error)
            if (linkSent) {
                Text(
                    stringResource(Res.string.account_reset_sent),
                    Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    color = C.OkText,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Btn3D(
                stringResource(
                    if (request.busy) {
                        Res.string.account_wait
                    } else if (create) {
                        Res.string.account_create
                    } else {
                        Res.string.account_sign_in
                    },
                ),
                Modifier.fillMaxWidth(),
                enabled = !request.busy,
                onClick = ::submit,
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (create || mayCreate) {
                    TextButton(::change, enabled = !request.busy) {
                        Text(
                            stringResource(if (create) Res.string.account_have_one else Res.string.account_have_none),
                            color = C.PrimaryText,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                TextButton(::forgot, enabled = !request.busy) {
                    Text(stringResource(Res.string.account_forgot), color = C.PrimaryText, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** `#rrggbb`, for the style sheet of a web page. */
internal fun Color.hex(): String = "#" + (toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')

private val FieldShape = RoundedCornerShape(16.dp)

/** An empty field has nothing but its border, so the border is as dark as the one of the checkbox. */
@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = C.Primary,
    unfocusedBorderColor = C.Muted,
    focusedLabelColor = C.PrimaryText,
)

@Composable
private fun PasswordField(value: String, onChange: (String) -> kotlin.Unit, label: String, type: ContentType, onDone: () -> kotlin.Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, onChange,
        Modifier.fillMaxWidth().semantics {
            contentType = type
        },
        label = { Text(label) }, singleLine = true, shape = FieldShape, colors = fieldColors(),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
    )
    TextButton({ visible = !visible }) {
        Text(
            stringResource(if (visible) Res.string.account_password_hide else Res.string.account_password_show),
            color = C.PrimaryText,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** What did not work; a screen reader reads it at once. */
@Composable
private fun Problem(message: StringResource?) {
    if (message != null) {
        Text(
            stringResource(message),
            Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Assertive },
            color = C.BadText,
            fontWeight = FontWeight.Bold,
        )
    }
}
