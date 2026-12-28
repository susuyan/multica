package ai.multica.android.ui.auth

import ai.multica.android.R
import ai.multica.android.data.SessionManager
import ai.multica.android.data.api.ApiException
import ai.multica.android.ui.components.PrimaryButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun userFacingError(error: Exception, network: String, fallback: String): String {
    if (error is ApiException) return error.message ?: fallback
    if (error is IOException) return network
    val message = error.message.orEmpty()
    if (message.contains("Failed to connect", ignoreCase = true) ||
        message.contains("Unable to resolve", ignoreCase = true) ||
        message.contains("timeout", ignoreCase = true)
    ) {
        return network
    }
    return message.ifBlank { fallback }
}

@Composable
fun LoginScreen(
    session: SessionManager,
    onCodeSent: (String) -> Unit,
) {
    val savedEmail by session.lastEmail.collectAsState()
    val currentApiUrl by session.apiUrl.collectAsState()

    var email by remember(savedEmail) { mutableStateOf(savedEmail) }
    var serverUrl by remember(currentApiUrl) { mutableStateOf(currentApiUrl) }
    var showServerField by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val networkError = stringResource(R.string.error_network)
    val sendFailed = stringResource(R.string.login_send_failed)

    LaunchedEffect(Unit) {
        delay(200)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    fun submit() {
        val trimmed = email.trim()
        if (trimmed.isEmpty() || submitting) return
        submitting = true
        error = null
        scope.launch {
            try {
                if (serverUrl.trim().isNotEmpty() && serverUrl.trim() != currentApiUrl) {
                    session.setCustomApiUrl(serverUrl)
                }
                session.sendCode(trimmed)
                onCodeSent(trimmed)
            } catch (e: Exception) {
                error = userFacingError(e, networkError, sendFailed)
            } finally {
                submitting = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("multica", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.login_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.login_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            placeholder = { Text(stringResource(R.string.login_email_placeholder)) },
            singleLine = true,
            shape = RoundedCornerShape(8.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() }),
            enabled = !submitting,
        )
        if (showServerField) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.login_server_url)) },
                placeholder = { Text("https://api.multica.ai") },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                enabled = !submitting,
            )
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            text = if (submitting) stringResource(R.string.login_sending) else stringResource(R.string.login_send_code),
            onClick = { submit() },
            enabled = !submitting && email.trim().isNotEmpty(),
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { showServerField = !showServerField }, enabled = !submitting) {
            Text(
                if (showServerField) currentApiUrl
                else stringResource(R.string.login_change_server, currentApiUrl.removePrefix("https://").removePrefix("http://")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun VerifyScreen(
    session: SessionManager,
    email: String,
    onBack: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var cooldown by remember { mutableIntStateOf(60) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val networkError = stringResource(R.string.error_network)
    val verifyFailed = stringResource(R.string.verify_failed)

    LaunchedEffect(Unit) {
        delay(200)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    LaunchedEffect(cooldown) {
        if (cooldown <= 0) return@LaunchedEffect
        delay(1000)
        cooldown -= 1
    }

    fun submit(value: String) {
        if (value.length != 6 || submitting) return
        submitting = true
        error = null
        scope.launch {
            try {
                session.verifyCode(email, value)
            } catch (e: Exception) {
                error = userFacingError(e, networkError, verifyFailed)
                code = ""
                submitting = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.verify_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.verify_sent_to, email), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = code,
            onValueChange = {
                val next = it.filter(Char::isDigit).take(6)
                code = next
                if (next.length == 6) submit(next)
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            singleLine = true,
            shape = RoundedCornerShape(8.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            enabled = !submitting,
        )
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error!!, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            text = if (submitting) stringResource(R.string.verify_verifying) else stringResource(R.string.verify_button),
            onClick = { submit(code) },
            enabled = !submitting && code.length == 6,
        )
        TextButton(
            onClick = {
                if (cooldown > 0) return@TextButton
                scope.launch {
                    try {
                        session.sendCode(email)
                        cooldown = 60
                    } catch (e: Exception) {
                        error = userFacingError(e, networkError, verifyFailed)
                    }
                }
            },
            enabled = cooldown == 0,
        ) {
            Text(
                if (cooldown > 0) stringResource(R.string.verify_resend_in, cooldown)
                else stringResource(R.string.verify_resend),
            )
        }
        TextButton(onClick = onBack) {
            Text(stringResource(R.string.verify_change_email))
        }
    }
}
