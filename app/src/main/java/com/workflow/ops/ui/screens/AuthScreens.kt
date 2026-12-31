package com.workflow.ops.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.workflow.ops.R
import com.workflow.ops.core.designsystem.BrandTokens
import com.workflow.ops.core.designsystem.PrimaryButton
import com.workflow.ops.core.designsystem.SecondaryButton
import com.workflow.ops.core.designsystem.WorkflowSpacing
import com.workflow.ops.core.security.ActiveSession
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// AUTH-01: Splash Screen
@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    LaunchedEffect(Unit) {
        delay(900)
        onFinished()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.brand_logo_saputra_group),
                contentDescription = "Logo Saputra Group",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(160.dp)
            )
            Spacer(Modifier.height(WorkflowSpacing.sm))
            Text(
                text = BrandTokens.TempBrandSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = BrandTokens.OnSurfaceVariantLight
            )
            Spacer(Modifier.height(WorkflowSpacing.xxl))
            CircularProgressIndicator(
                color = BrandTokens.SecondaryLight,
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.5.dp
            )
        }
    }
}

// AUTH-02: Login Screen
@Composable
fun LoginScreen(
    onLoginAttempt: suspend (String, String) -> Result<ActiveSession>,
    onLoginSuccess: (ActiveSession) -> Unit,
    onForgotPassword: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(WorkflowSpacing.xxl),
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                color = Color.White,
                shadowElevation = 2.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.brand_logo_saputra_group),
                    contentDescription = "Logo Saputra Group",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .padding(horizontal = WorkflowSpacing.lg, vertical = WorkflowSpacing.md)
                        .height(72.dp)
                )
            }
            Spacer(Modifier.height(WorkflowSpacing.md))
            Text(
                text = "Masuk untuk mengelola operasional secara offline–online.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(WorkflowSpacing.xxl))

            Card(
                shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(WorkflowSpacing.lg)) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; errorMessage = null },
                        label = { Text("Email") },
                        leadingIcon = { Icon(Icons.Outlined.MailOutline, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
                    )
                    Spacer(Modifier.height(WorkflowSpacing.md))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMessage = null },
                        label = { Text("Kata Sandi") },
                        leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
                    )
                    if (errorMessage != null) {
                        Spacer(Modifier.height(WorkflowSpacing.sm))
                        Text(
                            text = errorMessage!!,
                            color = BrandTokens.StatusDanger,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(Modifier.height(WorkflowSpacing.lg))
                    PrimaryButton(
                        text = if (isLoading) "Memverifikasi..." else "Masuk",
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            isLoading = true
                            errorMessage = null
                            scope.launch {
                                val res = onLoginAttempt(email, password)
                                isLoading = false
                                res.onSuccess(onLoginSuccess)
                                    .onFailure { errorMessage = it.message ?: "Gagal masuk." }
                            }
                        }
                    )
                    Spacer(Modifier.height(WorkflowSpacing.sm))
                    TextButton(
                        onClick = onForgotPassword,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Lupa akses / pemulihan akun?")
                    }
                }
            }
        }
    }
}

// AUTH-03: Account Recovery Screen
@Composable
fun RecoveryScreen(
    onBack: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(WorkflowSpacing.xxl),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Pemulihan Akun", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(WorkflowSpacing.xs))
        Text(
            "Pada mode offline-first lokal, reset kata sandi hanya dapat disetujui Owner/Administrator.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(WorkflowSpacing.lg))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email terdaftar") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
        )
        Spacer(Modifier.height(WorkflowSpacing.lg))
        if (submitted) {
            Text(
                "Permintaan pemulihan dicatat. Hubungi Administrator perusahaan Anda untuk reset akses.",
                color = BrandTokens.StatusSuccess,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(WorkflowSpacing.md))
        }
        PrimaryButton(
            text = "Ajukan Pemulihan",
            modifier = Modifier.fillMaxWidth(),
            enabled = email.isNotBlank(),
            onClick = { submitted = true }
        )
        Spacer(Modifier.height(WorkflowSpacing.sm))
        SecondaryButton(
            text = "Kembali ke Login",
            modifier = Modifier.fillMaxWidth(),
            onClick = onBack
        )
    }
}

@Composable
fun InitialPasswordChangeScreen(
    onSubmit: suspend (String) -> Result<Unit>,
    onCompleted: () -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(WorkflowSpacing.xxl),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Ganti Password Sementara", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(WorkflowSpacing.sm))
        Text(
            "Untuk keamanan, buat password baru sebelum melanjutkan. Gunakan minimal 12 karakter.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(WorkflowSpacing.lg))
        OutlinedTextField(
            value = newPassword,
            onValueChange = { newPassword = it; errorMessage = null },
            label = { Text("Password baru") },
            leadingIcon = { Icon(Icons.Outlined.Lock, null) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(WorkflowSpacing.md))
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; errorMessage = null },
            label = { Text("Ulangi password baru") },
            leadingIcon = { Icon(Icons.Outlined.Lock, null) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (errorMessage != null) {
            Spacer(Modifier.height(WorkflowSpacing.sm))
            Text(errorMessage.orEmpty(), color = BrandTokens.StatusDanger)
        }
        Spacer(Modifier.height(WorkflowSpacing.lg))
        PrimaryButton(
            text = if (isLoading) "Menyimpan..." else "Simpan Password Baru",
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                when {
                    newPassword.length < 12 -> errorMessage = "Password baru minimal 12 karakter."
                    newPassword != confirmPassword -> errorMessage = "Konfirmasi password tidak sama."
                    else -> {
                        isLoading = true
                        errorMessage = null
                        scope.launch {
                            onSubmit(newPassword)
                                .onSuccess { onCompleted() }
                                .onFailure {
                                    errorMessage = it.message ?: "Gagal mengganti password."
                                }
                            isLoading = false
                        }
                    }
                }
            }
        )
    }
}
