package com.example.camellando

import com.example.camellando.ui.notifications.NotificationItemUi
import com.example.camellando.ui.notifications.NotificationsUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationsUiStateTest {

    private val sampleItems = listOf(
        NotificationItemUi(
            id = "1",
            type = "OFFER_RECEIVED",
            title = "Nueva oferta recibida",
            body = "Carlos ofertó $45.00",
            relatedType = "OFFER",
            relatedId = "offer-1",
            isRead = false,
            timeLabel = "Ahora",
            createdAt = "2026-12-10T10:00:00Z"
        ),
        NotificationItemUi(
            id = "2",
            type = "COUNTER_OFFER_RECEIVED",
            title = "Nueva contraoferta recibida",
            body = "Juan propuso $60.00",
            relatedType = "OFFER",
            relatedId = "offer-2",
            isRead = true,
            timeLabel = "Hace 5 m",
            createdAt = "2026-12-10T09:55:00Z"
        ),
        NotificationItemUi(
            id = "3",
            type = "POST_COMMENT",
            title = "Nuevo comentario en tu publicación",
            body = "Ana comentó en tu servicio",
            relatedType = "POST",
            relatedId = "post-1",
            isRead = false,
            timeLabel = "Hace 10 m",
            createdAt = "2026-12-10T09:50:00Z"
        ),
        NotificationItemUi(
            id = "4",
            type = "COMMENT_REPLY",
            title = "Respondieron a tu comentario",
            body = "Pedro respondió a tu comentario",
            relatedType = "POST",
            relatedId = "post-1",
            isRead = false,
            timeLabel = "Hace 15 m",
            createdAt = "2026-12-10T09:45:00Z"
        )
    )

    @Test
    fun unreadCount_countsOnlyUnreadNotifications() {
        val state = NotificationsUiState(notifications = sampleItems)
        assertEquals(3, state.unreadCount)
    }

    @Test
    fun filteredNotifications_filtersOffersAndCommentsCorrectly() {
        val allState = NotificationsUiState(notifications = sampleItems, selectedFilter = "Todas")
        assertEquals(4, allState.filteredNotifications.size)

        val offersState = NotificationsUiState(notifications = sampleItems, selectedFilter = "Ofertas")
        assertEquals(listOf("1", "2"), offersState.filteredNotifications.map { it.id })

        val commentsState = NotificationsUiState(notifications = sampleItems, selectedFilter = "Comentarios")
        assertEquals(listOf("3", "4"), commentsState.filteredNotifications.map { it.id })
    }
}
