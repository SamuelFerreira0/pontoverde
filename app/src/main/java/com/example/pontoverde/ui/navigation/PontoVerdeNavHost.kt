package com.example.pontoverde.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.pontoverde.data.AuthRepository
import com.example.pontoverde.ui.auth.BoasVindasScreen
import com.example.pontoverde.ui.auth.LoginScreen
import com.example.pontoverde.ui.auth.RegistoScreen
import com.example.pontoverde.ui.camera.CameraScreen
import com.example.pontoverde.ui.map.MapScreen
import com.example.pontoverde.ui.permissions.PermissionsScreen
import com.example.pontoverde.ui.profile.ProfileScreen
import com.example.pontoverde.ui.report.ProblemType
import com.example.pontoverde.ui.report.ReportScreen
import com.example.pontoverde.ui.report.ReportSentScreen
import com.example.pontoverde.ui.result.ResultScreen
import com.example.pontoverde.ui.settings.AccountSettingsScreen
import com.example.pontoverde.viewmodel.AuthEvento
import com.example.pontoverde.viewmodel.AuthViewModel
import com.example.pontoverde.viewmodel.ResultViewModel
import com.example.pontoverde.ui.report.ReportHistoryScreen

@Composable
fun PontoVerdeNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    // Um só ResultViewModel, partilhado pela Câmara (que o preenche) e pelo ecrã de Resultado
    val resultViewModel: ResultViewModel = viewModel()
    // Problema que o utilizador acabou de sinalizar, para o ecrã "Report enviado"
    var problemaEnviado by remember { mutableStateOf(ProblemType.Full) }
    // Se já há sessão iniciada no Firebase, a app abre logo na câmara
    val inicio = remember {
        if (AuthRepository().estaAutenticado) Rotas.CAMARA else Rotas.BOAS_VINDAS
    }

    val entradaAtual by navController.currentBackStackEntryAsState()
    val rotaAtual = entradaAtual?.destination?.route
    val temBarra = rotaAtual in Rotas.barraInferior

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0), // cada ecrã trata das suas margens
        bottomBar = {
            if (temBarra) {
                BarraInferior(rotaAtual) { destino -> navController.irParaSeparador(destino) }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = inicio,
            modifier = Modifier
                .padding(padding)
                .then(if (temBarra) Modifier else Modifier.navigationBarsPadding())
        ) {
            // --- Fluxo de entrada ---
            composable(Rotas.BOAS_VINDAS) {
                BoasVindasScreen(
                    onCriarConta = { navController.navigate(Rotas.REGISTO) },
                    onEntrar = { navController.navigate(Rotas.LOGIN) }
                )
            }
            composable(Rotas.LOGIN) {
                val authViewModel: AuthViewModel = viewModel()
                val estado by authViewModel.uiState.collectAsStateWithLifecycle()
                // Quando o ViewModel avisa que a sessão foi iniciada, mudamos de ecrã
                LaunchedEffect(authViewModel) {
                    authViewModel.eventos.collect { evento ->
                        when (evento) {
                            AuthEvento.Autenticado -> navController.irParaPermissoes()
                        }
                    }
                }
                LoginScreen(
                    aCarregar = estado.aCarregar,
                    erro = estado.erro,
                    aviso = estado.aviso,
                    onVoltar = { navController.popBackStack() },
                    onEntrar = { email, password -> authViewModel.entrar(email, password) },
                    onEsqueciPassword = { email -> authViewModel.recuperarPassword(email) },
                    onCriarConta = {
                        navController.navigate(Rotas.REGISTO) {
                            popUpTo(Rotas.LOGIN) { inclusive = true }
                        }
                    }
                )
            }
            composable(Rotas.REGISTO) {
                val authViewModel: AuthViewModel = viewModel()
                val estado by authViewModel.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(authViewModel) {
                    authViewModel.eventos.collect { evento ->
                        when (evento) {
                            AuthEvento.Autenticado -> navController.irParaPermissoes()
                        }
                    }
                }
                RegistoScreen(
                    aCarregar = estado.aCarregar,
                    erro = estado.erro,
                    onVoltar = { navController.popBackStack() },
                    onCriarConta = { nome, email, password ->
                        authViewModel.criarConta(nome, email, password)
                    },
                    onEntrar = {
                        navController.navigate(Rotas.LOGIN) {
                            popUpTo(Rotas.REGISTO) { inclusive = true }
                        }
                    }
                )
            }
            composable(Rotas.PERMISSOES) {
                PermissionsScreen(
                    onPermitir = {
                        navController.navigate(Rotas.CAMARA) {
                            popUpTo(Rotas.PERMISSOES) { inclusive = true }
                        }
                    }
                )
            }

            // --- Ecrãs da barra de baixo ---
            composable(Rotas.CAMARA) {
                CameraScreen(
                    onScanned = { resultado ->
                        resultViewModel.onScan(resultado)
                        navController.navigate(Rotas.RESULTADO)
                    },
                    onPermissionNotNow = { navController.irParaSeparador(Rotas.MAPA) }
                )
            }
            composable(Rotas.MAPA) {
                MapScreen(onSinalizar = { navController.irParaSeparador(Rotas.REPORTAR) })
            }
            composable(Rotas.PERFIL) {
                ProfileScreen(
                    onSettings = { navController.navigate(Rotas.DEFINICOES) },
                    // Abre o histórico dos reportes do utilizador.
                    onVerReportes = { navController.navigate(Rotas.REPORTES) },
                    // Depois de terminar sessão, volta ao início e apaga a pilha de ecrãs.
                    onSair = { navController.irParaEntrada() },
                )
            }
            composable(Rotas.REPORTAR) {
                ReportScreen(
                    onSubmit = { problema, _ ->
                        problemaEnviado = problema
                        navController.navigate(Rotas.REPORT_ENVIADO) {
                            popUpTo(Rotas.REPORTAR) { inclusive = true }
                        }
                    }
                )
            }
            // --- Fora da barra ---
            composable(Rotas.RESULTADO) {
                ResultScreen(
                    viewModel = resultViewModel,
                    onBack = { navController.popBackStack() },
                    onVerEcoponto = { navController.irParaSeparador(Rotas.MAPA) },
                    onTentarOutraVez = { navController.popBackStack() },
                )
            }
            composable(Rotas.REPORT_ENVIADO) {
                ReportSentScreen(
                    problem = problemaEnviado,
                    onBackToMap = { navController.irParaSeparador(Rotas.MAPA) },
                    onGoToCamera = { navController.irParaSeparador(Rotas.CAMARA) }
                )
            }
            composable(Rotas.DEFINICOES) {
                AccountSettingsScreen(onBack = { navController.popBackStack() })
            }
            // Histórico dos reportes que o utilizador enviou.
            composable(Rotas.REPORTES) {
                ReportHistoryScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

/** Troca de separador sem empilhar ecrãs repetidos e guardando o estado de cada um. */
private fun NavHostController.irParaSeparador(rota: String) {
    navigate(rota) {
        popUpTo(Rotas.CAMARA) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Depois do login/registo: vai às permissões e apaga o fluxo de entrada da pilha. */
private fun NavHostController.irParaPermissoes() {
    navigate(Rotas.PERMISSOES) {
        popUpTo(Rotas.BOAS_VINDAS) { inclusive = true }
    }
}

/** Depois de terminar sessão: vai às boas-vindas e apaga todos os ecrãs da pilha. */
private fun NavHostController.irParaEntrada() {
    navigate(Rotas.BOAS_VINDAS) {
        popUpTo(graph.id) { inclusive = true }
    }
}