package com.multipedidos.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.multipedidos.app.platform.CloudSyncService
import com.multipedidos.app.platform.UsuarioLogado
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    cloudSyncService: CloudSyncService,
    onLoginSucesso: (UsuarioLogado) -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var carregando by remember { mutableStateOf(false) }
    var erro: String? by remember { mutableStateOf(null) }

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "MultiPedidos",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Entre com sua conta para acessar e sincronizar os pedidos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; erro = null },
                        label = { Text("E-mail") },
                        singleLine = true,
                        enabled = !carregando,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = senha,
                        onValueChange = { senha = it; erro = null },
                        label = { Text("Senha") },
                        singleLine = true,
                        enabled = !carregando,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (erro != null) {
                        Text(
                            text = erro!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        enabled = !carregando,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            when {
                                email.isBlank() -> erro = "Informe seu e-mail."
                                senha.isBlank() -> erro = "Informe sua senha."
                                else -> {
                                    carregando = true
                                    erro = null
                                    scope.launch {
                                        val resultado = cloudSyncService.entrar(email, senha)
                                        carregando = false
                                        resultado
                                            .onSuccess { usuario -> onLoginSucesso(usuario) }
                                            .onFailure { falha ->
                                                erro = falha.message ?: "E-mail ou senha inválidos."
                                            }
                                    }
                                }
                            }
                        }
                    ) {
                        Text(if (carregando) "Entrando..." else "Entrar")
                    }
                }
            }
        }
    }
}