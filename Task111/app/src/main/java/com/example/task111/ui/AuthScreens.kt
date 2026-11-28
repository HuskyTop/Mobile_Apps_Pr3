package com.example.task111.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.task111.data.model.UserRole
import com.example.task111.viewmodel.AuthDashboardState
import com.example.task111.viewmodel.AuthViewModel

// Root screen adapting UI layout and visible actions based on token role claims
@Composable
fun AuthDashboardScreen(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        val isWide = maxWidth >= 600.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AuthHeaderBlock()
                    LoginFormCard(
                        state = state,
                        onLoginChange = viewModel::onLoginChanged,
                        onPasswordChange = viewModel::onPasswordChanged,
                        onPresetSelect = viewModel::fillPresetCredentials,
                        onSignIn = viewModel::signIn
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SessionAndProtectedPanel(
                        state = state,
                        onLoadProfile = viewModel::loadProtectedResource,
                        onLoadAdminAudit = viewModel::loadAdminAuditResource,
                        onExpireToken = viewModel::expireTokenForTest,
                        onCorruptToken = viewModel::corruptTokenForTest,
                        onLogout = viewModel::logout
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AuthHeaderBlock()
                LoginFormCard(
                    state = state,
                    onLoginChange = viewModel::onLoginChanged,
                    onPasswordChange = viewModel::onPasswordChanged,
                    onPresetSelect = viewModel::fillPresetCredentials,
                    onSignIn = viewModel::signIn
                )
                SessionAndProtectedPanel(
                    state = state,
                    onLoadProfile = viewModel::loadProtectedResource,
                    onLoadAdminAudit = viewModel::loadAdminAuditResource,
                    onExpireToken = viewModel::expireTokenForTest,
                    onCorruptToken = viewModel::corruptTokenForTest,
                    onLogout = viewModel::logout
                )
            }
        }
    }
}

@Composable
private fun AuthHeaderBlock() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Token Auth & RBAC",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Mocked JWT, Retrofit Interceptor & Role-Based UI",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// Login card with mocked credential presets
@Composable
private fun LoginFormCard(
    state: AuthDashboardState,
    onLoginChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onPresetSelect: (String, String) -> Unit,
    onSignIn: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Sign In (Mocked Accounts)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.loginInput == "admin",
                    onClick = { onPresetSelect("admin", "admin123") },
                    label = { Text("Fill Admin") }
                )
                FilterChip(
                    selected = state.loginInput == "user",
                    onClick = { onPresetSelect("user", "user123") },
                    label = { Text("Fill User") }
                )
            }

            OutlinedTextField(
                value = state.loginInput,
                onValueChange = onLoginChange,
                label = { Text("Login") },
                singleLine = true,
                enabled = !state.isLoading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.passwordInput,
                onValueChange = onPasswordChange,
                label = { Text("Password") },
                singleLine = true,
                enabled = !state.isLoading,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (state.authError != null) {
                Text(
                    text = state.authError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium
                )
            }

            if (state.authFeedback != null) {
                Text(
                    text = state.authFeedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            Button(
                onClick = onSignIn,
                enabled = !state.isLoading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text("Sign In & Issue Token")
                }
            }
        }
    }
}

// Session card and role-restricted protected resource controls
@Composable
private fun SessionAndProtectedPanel(
    state: AuthDashboardState,
    onLoadProfile: () -> Unit,
    onLoadAdminAudit: () -> Unit,
    onExpireToken: () -> Unit,
    onCorruptToken: () -> Unit,
    onLogout: () -> Unit
) {
    val claims = state.activeClaims

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Active Session & Token State",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )

            if (claims == null) {
                Text(
                    text = "No active token. Protected endpoints will return HTTP 401.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            } else {
                Text(
                    text = "User: ${claims.fullName} (@${claims.username})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Decoded Role: ${claims.role.name}  |  Status: ${if (state.isTokenExpired) "EXPIRED" else "VALID"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.isTokenExpired) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Bearer: ${state.rawTokenPreview.orEmpty()}",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider()

            // Available regardless of role to test Interceptor & 401/200 responses
            Button(
                onClick = onLoadProfile,
                enabled = !state.isLoading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Fetch Protected Profile (/api/profile)")
            }

            // Role-based UI adaptation: Admin panel is rendered only for ADMIN role
            if (claims?.role == UserRole.ADMIN) {
                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Administrator Control Zone",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Button(
                            onClick = onLoadAdminAudit,
                            enabled = !state.isLoading,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Run Security Audit (/api/admin/audit)")
                        }
                        if (state.adminDataResult != null) {
                            Text(
                                text = state.adminDataResult,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            if (state.protectedDataResult != null) {
                Text(
                    text = state.protectedDataResult,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            if (state.protectedDataError != null) {
                Text(
                    text = state.protectedDataError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }

            if (claims != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExpireToken,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Expire Token")
                    }
                    OutlinedButton(
                        onClick = onCorruptToken,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Corrupt")
                    }
                    OutlinedButton(
                        onClick = onLogout,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Logout")
                    }
                }
            }
        }
    }
}