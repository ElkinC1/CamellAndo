package com.example.camellando.ui.navigation

sealed class Screen(val route: String) {
    object SessionGate : Screen("session_gate")
    object Login : Screen("login")
    object Register : Screen("register")
    object ServiceProfileSetup : Screen("service_profile_setup")
    object CreateOffer : Screen("create_offer/{postId}") {
        fun createRoute(postId: String): String =
            "create_offer/${android.net.Uri.encode(postId)}"
    }
    object CreateDirectOffer : Screen("create_direct_offer/{providerId}") {
        fun createRoute(providerId: String): String =
            "create_direct_offer/${android.net.Uri.encode(providerId)}"
    }
    object Notifications : Screen("notifications")
    object Negotiation : Screen("negotiation/{offerId}") {
        fun createRoute(offerId: String): String =
            "negotiation/${android.net.Uri.encode(offerId)}"
    }
    object ProviderProfile : Screen("provider_profile?userId={userId}") {
        fun createRoute(userId: String? = null): String =
            if (!userId.isNullOrBlank()) {
                "provider_profile?userId=${android.net.Uri.encode(userId)}"
            } else {
                "provider_profile"
            }
    }
    object Home : Screen("home")
    object MyProfile : Screen("my_profile")
    object CreatePost : Screen("create_post")
    object Search : Screen("search")
    object ServicePostDetail : Screen("service_post_detail/{postId}") {
        fun createRoute(postId: String): String =
            "service_post_detail/${android.net.Uri.encode(postId)}"
    }
    object ProviderDetail : Screen("provider_detail?userId={userId}") {
        fun createRoute(userId: String? = null): String =
            if (!userId.isNullOrBlank()) {
                "provider_detail?userId=${android.net.Uri.encode(userId)}"
            } else {
                "provider_detail"
            }
    }
    object OfferReceived : Screen("offer_received")
    object CounterOffer : Screen("counter_offer")
    object ClientProfile : Screen("client_profile")
    object EditProfile : Screen("edit_profile")
    object PrivacySecurity : Screen("privacy_security")
    object Chat : Screen("chat")
    object AgreementReached : Screen("agreement_reached")
    object CounterOfferReceived : Screen("counter_offer_received")
}
