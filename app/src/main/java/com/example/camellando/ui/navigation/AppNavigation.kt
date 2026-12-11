package com.example.camellando.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.camellando.ui.auth.*
import com.example.camellando.data.model.AuthSessionState
import com.example.camellando.ui.chat.*
import com.example.camellando.ui.feed.*
import com.example.camellando.ui.negotiation.*
import com.example.camellando.ui.notifications.*
import com.example.camellando.ui.profile.*
import com.example.camellando.ui.search.*

private const val PROFILE_CHANGED_AFTER_EDIT = "profileChangedAfterEdit"

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val loginViewModel: LoginViewModel = hiltViewModel()
    val loginUiState by loginViewModel.uiState.collectAsStateWithLifecycle()
    val chatViewModel: ChatViewModel = hiltViewModel()
    val chatUiState by chatViewModel.uiState.collectAsStateWithLifecycle()
    val notificationsViewModel: NotificationsViewModel = hiltViewModel()
    val notificationsUiState by notificationsViewModel.uiState.collectAsStateWithLifecycle()
    val sessionViewModel: SessionViewModel = hiltViewModel()
    val sessionState by sessionViewModel.sessionState.collectAsStateWithLifecycle()
    val registerViewModel: RegisterViewModel = hiltViewModel()
    val registerUiState by registerViewModel.uiState.collectAsStateWithLifecycle()
    val profileSettingsViewModel: ProfileSettingsViewModel = hiltViewModel()
    val profileSettingsState by profileSettingsViewModel.uiState.collectAsStateWithLifecycle()
    val serviceProfileSetupViewModel: ServiceProfileSetupViewModel = hiltViewModel()
    val navigateToHome: () -> Unit = {
        navController.navigate(Screen.Home.route) {
            popUpTo(Screen.Home.route) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    LaunchedEffect(loginUiState.isPasswordRecovery) {
        if (loginUiState.isPasswordRecovery) {
            navController.navigate(Screen.Login.route) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(profileSettingsState.signedOut) {
        if (profileSettingsState.signedOut) {
            loginViewModel.clearSensitiveFields()
            navController.navigate(Screen.Login.route) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
            profileSettingsViewModel.onNavigationHandled()
        }
    }

    val navigateToEditProfile: () -> Unit = {
        navController.navigate(Screen.EditProfile.route) { launchSingleTop = true }
    }
    val navigateToPrivacySecurity: () -> Unit = {
        navController.navigate(Screen.PrivacySecurity.route) { launchSingleTop = true }
    }

    LaunchedEffect(sessionState) {
        if (sessionState is AuthSessionState.SignedIn) {
            chatViewModel.cargarChats()
            notificationsViewModel.refresh()
        }
    }

    val navigateToChatWithUser: (String) -> Unit = { otherUserId ->
        chatViewModel.iniciarChatCon(otherUserId)
        navController.navigate(Screen.Chat.route) { launchSingleTop = true }
    }

    NavHost(
        navController = navController,
        startDestination = Screen.SessionGate.route
    ) {
        composable(Screen.SessionGate.route) {
            LaunchedEffect(sessionState) {
                val destination = when (sessionState) {
                    is AuthSessionState.SignedIn -> if (loginUiState.isPasswordRecovery) {
                        Screen.Login.route
                    } else {
                        Screen.Home.route
                    }
                    AuthSessionState.SignedOut -> Screen.Login.route
                    AuthSessionState.Checking,
                    AuthSessionState.SessionUnavailable -> null
                }
                if (destination != null) {
                    navController.navigate(destination) {
                        popUpTo(Screen.SessionGate.route) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }

            when (sessionState) {
                AuthSessionState.Checking -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                AuthSessionState.SessionUnavailable -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                    ) {
                        Text("No se pudo comprobar la sesión.")
                        Button(onClick = {
                            navController.navigate(Screen.Login.route) {
                                popUpTo(Screen.SessionGate.route) { inclusive = true }
                                launchSingleTop = true
                            }
                        }) {
                            Text("Ir al inicio de sesión")
                        }
                    }
                }
                else -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }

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
        composable(
            route = Screen.CreateOffer.route,
            arguments = listOf(navArgument("postId") { type = NavType.StringType })
        ) {
            CreateOfferDialog(
                onDismiss = { navController.popBackStack() },
                onOfertar = {
                    notificationsViewModel.refresh()
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = Screen.CreateDirectOffer.route,
            arguments = listOf(navArgument("providerId") { type = NavType.StringType })
        ) {
            CreateOfferDialog(
                onDismiss = { navController.popBackStack() },
                onOfertar = {
                    notificationsViewModel.refresh()
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = Screen.ProviderProfile.route,
            arguments = listOf(
                navArgument("userId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val targetUserId = backStackEntry.arguments?.getString("userId")
            val providerCvViewModel: ProviderCvViewModel = hiltViewModel()
            val cvState by providerCvViewModel.uiState.collectAsStateWithLifecycle()
            val profileChangedAfterEdit by backStackEntry.savedStateHandle
                .getStateFlow(PROFILE_CHANGED_AFTER_EDIT, false)
                .collectAsStateWithLifecycle()

            LaunchedEffect(profileChangedAfterEdit) {
                if (profileChangedAfterEdit) {
                    providerCvViewModel.refresh()
                    backStackEntry.savedStateHandle[PROFILE_CHANGED_AFTER_EDIT] = false
                }
            }

            when {
                cvState.isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }

                cvState.profile?.role == com.example.camellando.data.model.UserRole.CLIENT -> {
                    val clientProfileViewModel: ClientProfileViewModel = hiltViewModel()
                    ClientProfileScreen(
                        viewModel = clientProfileViewModel,
                        onSignOut = profileSettingsViewModel::signOut,
                        isSigningOut = profileSettingsState.isSigningOut,
                        signOutError = profileSettingsState.errorMessage,
                        onBack = { navController.popBackStack() },
                        onViewDetail = { providerId ->
                            navController.navigate(Screen.ProviderDetail.createRoute(providerId))
                        },
                        onEditProfile = navigateToEditProfile,
                        onPrivacySecurity = navigateToPrivacySecurity
                    )
                }

                else -> {
                    ProviderProfileScreen(
                        cvViewModel = providerCvViewModel,
                        onBack = { navController.popBackStack() },
                        onStartChat = navigateToChatWithUser,
                        onRequestQuote = { providerId ->
                            navController.navigate(Screen.CreateDirectOffer.createRoute(providerId)) { launchSingleTop = true }
                        },
                        onNavigateToPortfolio = {
                            navController.navigate(
                                Screen.ProviderDetail.createRoute(cvState.profile?.id ?: targetUserId)
                            )
                        },
                        onSignOut = profileSettingsViewModel::signOut,
                        isSigningOut = profileSettingsState.isSigningOut,
                        signOutError = profileSettingsState.errorMessage,
                        onEditProfile = navigateToEditProfile,
                        onPrivacySecurity = navigateToPrivacySecurity
                    )
                }
            }
        }

        composable(Screen.Home.route) { backStackEntry ->
            val homeViewModel: HomeViewModel = hiltViewModel()
            val pendingCommentsPostId by backStackEntry.savedStateHandle
                .getStateFlow<String?>("openCommentsPostId", null)
                .collectAsStateWithLifecycle()

            LaunchedEffect(pendingCommentsPostId) {
                val postId = pendingCommentsPostId
                if (!postId.isNullOrBlank()) {
                    homeViewModel.abrirComentariosPorPostId(postId)
                    backStackEntry.savedStateHandle["openCommentsPostId"] = null
                }
            }

            HomeScreen(
                viewModel = homeViewModel,
                navController = navController,
                onNavigateToCreatePost = {
                    navController.navigate(Screen.CreatePost.route)
                },
                onNavigateToDetail = { postId ->
                    navController.navigate(Screen.CreateOffer.createRoute(postId)) {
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
                onNavigateToProviderProfile = { providerId ->
                    navController.navigate(Screen.ProviderProfile.createRoute(providerId))
                },
                onContactarProveedor = navigateToChatWithUser,
                unreadMessagesCount = chatUiState.unreadMessagesCount,
                unreadNotificationsCount = notificationsUiState.unreadCount,
                onRefreshNotifications = { notificationsViewModel.refresh() },
                onNavigateToChat = {
                    navController.navigate(Screen.Chat.route)
                },
                onNavigateToOfferReceived = {
                    navController.navigate(Screen.Notifications.route) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Screen.MyProfile.route) { backStackEntry ->
            val profileViewModel: ClientProfileViewModel = hiltViewModel()
            val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()
            val profileChangedAfterEdit by backStackEntry.savedStateHandle
                .getStateFlow(PROFILE_CHANGED_AFTER_EDIT, false)
                .collectAsStateWithLifecycle()

            when {
                profileState.isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }

                profileState.profile?.role == com.example.camellando.data.model.UserRole.PROVIDER -> {
                    val providerCvViewModel: ProviderCvViewModel = hiltViewModel()
                    LaunchedEffect(profileChangedAfterEdit) {
                        if (profileChangedAfterEdit) {
                            providerCvViewModel.refresh()
                            backStackEntry.savedStateHandle[PROFILE_CHANGED_AFTER_EDIT] = false
                        }
                    }
                    Column(Modifier.fillMaxSize()) {
                        ProviderProfileScreen(
                            modifier = Modifier.weight(1f),
                            cvViewModel = providerCvViewModel,
                            onNavigateToPortfolio = {
                                navController.navigate(
                                    Screen.ProviderDetail.createRoute(profileState.profile?.id)
                                )
                            },
                            onSignOut = profileSettingsViewModel::signOut,
                            isSigningOut = profileSettingsState.isSigningOut,
                            signOutError = profileSettingsState.errorMessage,
                            onEditProfile = navigateToEditProfile,
                            onPrivacySecurity = navigateToPrivacySecurity
                        )
                        com.example.camellando.ui.components.BottomNavigationBar(navController, unreadMessagesCount = chatUiState.unreadMessagesCount)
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
                        onViewDetail = { providerId ->
                            navController.navigate(Screen.ProviderDetail.createRoute(providerId))
                        },
                        onEditProfile = navigateToEditProfile,
                        onPrivacySecurity = navigateToPrivacySecurity
                    )
                    com.example.camellando.ui.components.BottomNavigationBar(navController, unreadMessagesCount = chatUiState.unreadMessagesCount)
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
                onProviderClick = { providerId ->
                    navController.navigate(Screen.ProviderProfile.createRoute(providerId))
                },
                onPostClick = { postId ->
                    navController.navigate(Screen.ServicePostDetail.createRoute(postId))
                },
                unreadMessagesCount = chatUiState.unreadMessagesCount
            )
        }

        composable(
            route = Screen.ServicePostDetail.route,
            arguments = listOf(navArgument("postId") { type = NavType.StringType })
        ) { backStackEntry ->
            ServicePostDetailScreen(
                onBack = { navController.popBackStack() },
                onProviderClick = { providerId ->
                    navController.navigate(Screen.ProviderProfile.createRoute(providerId))
                },
                onStartChat = navigateToChatWithUser,
                onCotizar = { postId ->
                    navController.navigate(Screen.CreateOffer.createRoute(postId)) { launchSingleTop = true }
                }
            )
        }

        composable(Screen.Notifications.route) {
            NotificationsScreen(
                viewModel = notificationsViewModel,
                onBack = { navController.popBackStack() },
                onOpenOffer = { offerId ->
                    navController.navigate(Screen.Negotiation.createRoute(offerId)) {
                        launchSingleTop = true
                    }
                },
                onOpenPostComments = { postId ->
                    runCatching {
                        navController.getBackStackEntry(Screen.Home.route)
                            .savedStateHandle["openCommentsPostId"] = postId
                    }
                    val popped = navController.popBackStack(Screen.Home.route, inclusive = false)
                    if (!popped) {
                        navController.navigate(Screen.Home.route) { launchSingleTop = true }
                    }
                }
            )
        }

        composable(
            route = Screen.Negotiation.route,
            arguments = listOf(navArgument("offerId") { type = NavType.StringType })
        ) {
            NegotiationFlowScreen(
                onOpenChat = { userId ->
                    navController.popBackStack()
                    navigateToChatWithUser(userId)
                },
                onClose = {
                    notificationsViewModel.refresh()
                    navController.popBackStack()
                },
                onViewAgreementDetails = {
                    notificationsViewModel.refresh()
                    navController.navigate(Screen.MyProfile.route) {
                        popUpTo(Screen.Home.route) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(
            route = Screen.ProviderDetail.route,
            arguments = listOf(
                navArgument("userId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) {
            ProviderDetailScreen(onBack = { navController.popBackStack() })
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
                    navController.popBackStack()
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
                    navController.popBackStack()
                },
                onRechazarContraoferta = navigateToHome
            )
        }

        composable(Screen.ClientProfile.route) {
            val clientProfileViewModel: ClientProfileViewModel = hiltViewModel()
            ClientProfileScreen(
                viewModel = clientProfileViewModel,
                onSignOut = profileSettingsViewModel::signOut,
                isSigningOut = profileSettingsState.isSigningOut,
                signOutError = profileSettingsState.errorMessage,
                onBack = {
                    navController.popBackStack()
                },
                onViewDetail = { providerId ->
                    navController.navigate(Screen.ProviderDetail.createRoute(providerId))
                },
                onEditProfile = navigateToEditProfile,
                onPrivacySecurity = navigateToPrivacySecurity
            )
        }

        composable(Screen.EditProfile.route) {
            val previousProfileEntry = navController.previousBackStackEntry
            EditProfileScreen(
                onBack = {
                    previousProfileEntry?.savedStateHandle?.set(PROFILE_CHANGED_AFTER_EDIT, true)
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.PrivacySecurity.route) {
            PrivacySecurityScreen(
                onBack = { navController.popBackStack() },
                onSignOut = profileSettingsViewModel::signOut,
                isSigningOut = profileSettingsState.isSigningOut
            )
        }

        composable(Screen.Chat.route) {
            ChatScreen(
                viewModel = chatViewModel,
                navController = navController,
                onBack = {
                    navController.popBackStack()
                },
                onOpenUserProfile = { userId ->
                    navController.navigate(Screen.ProviderProfile.createRoute(userId)) { launchSingleTop = true }
                },
                onQuote = { userId ->
                    navController.navigate(Screen.ProviderProfile.createRoute(userId)) { launchSingleTop = true }
                },
                unreadMessagesCount = chatUiState.unreadMessagesCount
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
