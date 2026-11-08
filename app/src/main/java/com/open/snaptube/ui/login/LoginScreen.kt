package com.open.snaptube.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.ui.components.PrimaryButton
import com.open.snaptube.ui.theme.AppColors
import com.open.snaptube.ui.theme.AppTheme

/** REFERENCE screen: stateful wrapper (VM + collect) + stateless content with a @Preview. */
@Composable
fun LoginScreen(vm: LoginViewModel = viewModel(factory = LoginViewModel.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    LoginContent(state, vm::onLoginChange, vm::onPinChange, vm::submit)
}

@Composable
private fun LoginContent(
    state: LoginViewModel.UiState,
    onLogin: (String) -> Unit,
    onPin: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(AppColors.Brand).imePadding().padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.login_title), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Card(colors = CardDefaults.cardColors(containerColor = AppColors.Surface)) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.login_id), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                OutlinedTextField(state.login, onLogin, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.login_pin), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                OutlinedTextField(
                    value = state.pin,
                    onValueChange = onPin,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                state.error?.let {
                    Text(stringResource(it), color = AppColors.Danger, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(16.dp))
                if (state.loading) {
                    CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                } else {
                    PrimaryButton(stringResource(R.string.login_submit), onSubmit, Modifier.fillMaxWidth(), enabled = state.canSubmit)
                }
            }
        }
    }
}

@Preview
@Composable
private fun LoginPreview() = AppTheme { LoginContent(LoginViewModel.UiState(login = "user1"), {}, {}, {}) }
