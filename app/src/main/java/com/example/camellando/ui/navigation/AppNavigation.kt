package com.example.camellando.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.camellando.data.di.AppContainer
import com.example.camellando.data.di.AppViewModelFactory
import com.example.camellando.ui.auth.*
import com.example.camellando.ui.chat.*
import com.example.camellando.ui.feed.*
import com.example.camellando.ui.negotiation.*
import com.example.camellando.ui.profile.*
import com.example.camellando.ui.search.*

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val authViewModelFactory = remember {
        AppViewModelFactory(
            AppContainer.authRepository,
            AppContainer.profileRepository,
            AppContainer.storageRepository
        )
    }
    val loginViewModel: LoginViewModel = viewModel(
        factory = authViewModelFactory
    )
    val registerViewModel: RegisterViewModel = viewModel(
        factory = authViewModelFactory
    )
    val registerUiState by registerViewModel.uiState.collectAsStateWithLifecycle()
    val profileSettingsViewModel: ProfileSettingsViewModel = viewModel(
        factory = authViewModelFactory
    )
    val profileSettingsState by profileSettingsViewModel.uiState.collectAsStateWithLifecycle()
    val serviceProfileSetupViewModel: ServiceProfileSetupViewModel = viewModel(
        factory = authViewModelFactory
    )
    val navigateToHome: () -> Unit = {
        navController.navigate(Screen.Home.route) {
            popUpTo(Screen.Home.route) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    LaunchedEffect(profileSettingsState.signedOut) {
        if (profileSettingsState.signedOut) {
            navController.navigate(Screen.Login.route) {
                popUpTo(Screen.Home.route) { inclusive = true }
                launchSingleTop = true
            }
            profileSettingsViewModel.onNavigationHandled()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Screen.Login.route
    ) {
        composable(Screen.Login.route) {
            LoginScreen(
                loginViewModel = loginViewModel,
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                },
                onGoogleProfileSetupRequired = {
                    registerViewModel.startGoogleProfileCompletion()
                    navController.navigate(Screen.Register.route) {
                        popUpTo(Screen.Login.route) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onLoginSuccess = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Login.route) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Screen.Register.route) {
            RegisterScreen(
                viewModel = registerViewModel,
                onNavigateBack = {
                    if (registerUiState.isGoogleProfileCompletion) {
                        registerViewModel.cancelGoogleProfileCompletion()
                    }
                    navController.popBackStack()
                },
                onNavigateToLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Login.route) {
                            inclusive = false
                        }
                        launchSingleTop = true
                    }
                },
                onRegisterClientSuccess = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Login.route) {
                            inclusive = false
                        }
                        launchSingleTop = true
                    }
                },
                onRegisterProviderSuccess = {
                    navController.navigate(Screen.ServiceProfileSetup.route)
                },
                onGoogleProfileCompletionSuccess = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Screen.ServiceProfileSetup.route) {
            ServiceProfileSetupScreen(
                viewModel = serviceProfileSetupViewModel,
                isRegistering = registerUiState.isLoading,
                registrationError = registerUiState.errorMessage,
                registrationSucceeded = registerUiState.registerSucceeded &&
                    registerUiState.successRole == com.example.camellando.data.model.UserRole.PROVIDER,
                isGoogleProfileCompletion = registerUiState.isGoogleProfileCompletion,
                onBackClick = {
                    if (!navController.popBackStack()) {
                        navController.navigate(Screen.Register.route)
                    }
                },
                onRegisterProvider = registerViewModel::registerProvider,
                onRegistrationFinished = {
                    val isGoogleProfileCompletion = registerUiState.isGoogleProfileCompletion
                    registerViewModel.onRegistrationNavigationHandled()
                    navController.navigate(
                        if (isGoogleProfileCompletion) Screen.Home.route else Screen.Login.route
                    ) {
                        popUpTo(Screen.Login.route) {
                            inclusive = isGoogleProfileCompletion
                        }
                        launchSingleTop = true
                    }
                }
            )
        }


        // Crear una oferta
        composable(Screen.CreateOffer.route) {
            CreateOfferDialog(
                onDismiss = navigateToHome,
                onOfertar = {
                    navigateToHome()
                }
            )
        }

        composable(Screen.ProviderProfile.route) {
            val providerCvViewModel: ProviderCvViewModel = viewModel(factory = authViewModelFactory)
            ProviderProfileScreen(
                cvViewModel = providerCvViewModel,
                onNavigateToPortfolio = { navController.navigate(Screen.ProviderDetail.route) },
                onSignOut = profileSettingsViewModel::signOut,
                isSigningOut = profileSettingsState.isSigningOut,
                signOutError = profileSettingsState.errorMessage
            )
        }

        composable(Screen.Home.route) {
            HomeScreen(
                navController = navController,
                onNavigateToCreatePost = {
                    navController.navigate(Screen.CreatePost.route)
                },
                onNavigateToDetail = { postId ->
                    navController.navigate(Screen.CreateOffer.route) {
                        launchSingleTop = true
                    }
                },
                onNavigateToSearch = {
                    navController.navigate(Screen.Search.route)
                },
                onNavigateToProfile = {
                    navController.navigate(Screen.MyProfile.route) { launchSingleTop = true }
                },
                onNavigateToMyProfile = {
                    navController.navigate(Screen.MyProfile.route) { launchSingleTop = true }
                },
                onNavigateToProviderProfile = {
                    navController.navigate(Screen.ProviderProfile.route)
                },
                onNavigateToChat = {
                    navController.navigate(Screen.Chat.route)
                },
                onNavigateToOfferReceived = {
                    navController.navigate(Screen.OfferReceived.route)
                }
            )
        }

        composable(Screen.MyProfile.route) {
            val profileViewModel: ClientProfileViewModel = viewModel(factory = authViewModelFactory)
            val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()

            when {
                profileState.isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }

                profileState.profile?.role == com.example.camellando.data.model.UserRole.PROVIDER -> {
                    val providerCvViewModel: ProviderCvViewModel = viewModel(factory = authViewModelFactory)
                    Column(Modifier.fillMaxSize()) {
                        ProviderProfileScreen(
                            modifier = Modifier.weight(1f),
                            cvViewModel = providerCvViewModel,
                            onNavigateToPortfolio = {
                                navController.navigate(Screen.ProviderDetail.route)
                            },
                            onSignOut = profileSettingsViewModel::signOut,
                            isSigningOut = profileSettingsState.isSigningOut,
                            signOutError = profileSettingsState.errorMessage
                        )
                        com.example.camellando.ui.components.BottomNavigationBar(navController)
                    }
                }

                else -> Column(Modifier.fillMaxSize()) {
                    ClientProfileScreen(
                        viewModel = profileViewModel,
                        modifier = Modifier.weight(1f),
                        onBack = navigateToHome,
                        onSignOut = profileSettingsViewModel::signOut,
                        isSigningOut = profileSettingsState.isSigningOut,
                        signOutError = profileSettingsState.errorMessage,
                        onViewDetail = {
                            navController.navigate(Screen.ProviderDetail.route)
                        }
                    )
                    com.example.camellando.ui.components.BottomNavigationBar(navController)
                }
            }
        }

        composable(Screen.CreatePost.route) {
            val navigateToHome = {
                val popped = navController.popBackStack(
                    Screen.Home.route,
                    inclusive = false
                )

                if (!popped) {
                    navController.navigate(Screen.Home.route) {
                        launchSingleTop = true
                    }
                }
            }

            CreatePostScreen(
                onCloseClick = {
                    navigateToHome()
                },
                onPostCreated = {
                    navigateToHome()
                }
            )
        }

        composable(Screen.Search.route) {
            SearchScreen(
                navController = navController,
                onNavigateHome = {
                    navController.navigate(Screen.Home.route)
                },
                onNavigateMessages = {
                    navController.navigate(Screen.Chat.route)
                },
                onNavigateProfile = {
                    navController.navigate(Screen.MyProfile.route) { launchSingleTop = true }
                },
                onNavigateMenu = {
                    navController.navigate(Screen.MyProfile.route) { launchSingleTop = true }
                },
                onProviderClick = {
                    navController.navigate(Screen.ProviderDetail.route)
                }
            )
        }

        composable(Screen.ProviderDetail.route) {
            ProviderDetailScreen(onBack = {navController.popBackStack()})
        }


        // Oferta recibida
        composable(Screen.OfferReceived.route) {
            OfferReceivedDialog(
                onDismiss = navigateToHome,
                onAceptarOferta = {
                    navController.navigate(Screen.AgreementReached.route)
                },
                onContraoferta = {
                    navController.navigate(Screen.CounterOffer.route)
                },
                onRechazarOferta = navigateToHome
            )
        }

        // Contraoferta
        composable(Screen.CounterOffer.route) {
            CounterOfferReceivedDialog(
                onDismiss = navigateToHome,
                onAceptarContraoferta = {
                    navController.navigate(Screen.AgreementReached.route)
                },
                onContraoferta = {
                    navController.navigate(Screen.CreateOffer.route)
                },
                onRechazarContraoferta = navigateToHome
            )
        }

        composable(Screen.CounterOfferReceived.route) {
            CounterOfferReceivedDialog(
                onDismiss = navigateToHome,
                onAceptarContraoferta = {
                    navController.navigate(Screen.AgreementReached.route)
                },
                onContraoferta = {
                    navController.navigate(Screen.CreateOffer.route)
                },
                onRechazarContraoferta = navigateToHome
            )
        }

        composable(Screen.ClientProfile.route) {
            val clientProfileViewModel: ClientProfileViewModel = viewModel(factory = authViewModelFactory)
            ClientProfileScreen(
                viewModel = clientProfileViewModel,
                onSignOut = profileSettingsViewModel::signOut,
                isSigningOut = profileSettingsState.isSigningOut,
                signOutError = profileSettingsState.errorMessage,
                onBack = {
                    navController.popBackStack()
                },
                onViewDetail = {
                    navController.navigate(Screen.ProviderDetail.route)
                }
            )
        }

        composable(Screen.Chat.route) {
            ChatScreen(
                navController = navController,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        // Acuerdo alcanzado al aceptar la oferta
        composable(Screen.AgreementReached.route) {
            val navigateToHome = {
                navController.navigate(Screen.Home.route) {
                    popUpTo(Screen.Home.route) {
                        inclusive = false
                    }
                    launchSingleTop = true
                }
            }

            AgreementReachedDialog(
                onDismiss = navigateToHome,
                onReadyClicked = navigateToHome
            )
        }
    }
}
