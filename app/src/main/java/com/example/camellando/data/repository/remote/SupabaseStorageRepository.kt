package com.example.camellando.data.repository.remote

import com.example.camellando.data.repository.StorageRepository
import com.example.camellando.data.repository.repositorySafeCall
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

class SupabaseStorageRepository @Inject constructor(
    private val supabase: SupabaseClient
) : StorageRepository {

    override suspend fun uploadImage(
        path: String,
        bytes: ByteArray,
        contentType: String
    ): Result<String> = repositorySafeCall {
        require(contentType.startsWith("image/")) { "El archivo debe ser una imagen." }
        supabase.storage.from(IMAGES_BUCKET).upload(path, bytes) {
            upsert = true
            this.contentType = ContentType.parse(contentType)
        }
        path
    }

    override suspend fun uploadCv(
        path: String,
        bytes: ByteArray,
        contentType: String
    ): Result<String> = repositorySafeCall {
        require(contentType == PDF_CONTENT_TYPE) { "El CV debe estar en formato PDF." }
        require(path.lowercase().endsWith(".pdf")) { "La ruta del CV debe terminar en .pdf." }
        val userId = supabase.auth.currentUserOrNull()?.id
            ?: error("Inicia sesión nuevamente para subir tu CV.")
        require(path.substringBefore('/') == userId) {
            "El CV debe guardarse dentro de la carpeta del usuario autenticado."
        }
        supabase.storage.from(CV_BUCKET).upload(path, bytes) {
            upsert = false
            this.contentType = ContentType.parse(contentType)
        }
        path
    }

    override fun getPublicImageUrl(path: String): String {
        if (path.startsWith("http://") || path.startsWith("https://") || path.startsWith("file://") || path.startsWith("/")) {
            return path
        }
        return supabase.storage.from(IMAGES_BUCKET).publicUrl(path)
    }

    override suspend fun createCvSignedUrl(
        path: String,
        expiresInSeconds: Long
    ): Result<String> = repositorySafeCall {
        require(expiresInSeconds > 0) { "La duración del enlace debe ser positiva." }
        supabase.storage.from(CV_BUCKET)
            .createSignedUrl(path, expiresInSeconds.seconds)
    }

    override suspend fun deleteImage(path: String): Result<Unit> = repositorySafeCall {
        supabase.storage.from(IMAGES_BUCKET).delete(path)
        Unit
    }

    override suspend fun deleteCv(path: String): Result<Unit> = repositorySafeCall {
        supabase.storage.from(CV_BUCKET).delete(path)
        Unit
    }

    override suspend fun uploadChatAttachment(
        path: String,
        bytes: ByteArray,
        contentType: String
    ): Result<String> = repositorySafeCall {
        require(bytes.isNotEmpty()) { "El archivo está vacío." }
        require(bytes.size <= MAX_CHAT_ATTACHMENT_BYTES) { "El archivo supera el límite de 20 MB." }
        require(isAllowedChatMimeType(contentType)) { "Este tipo de archivo no está permitido." }
        val userId = supabase.auth.currentUserOrNull()?.id
            ?: error("Inicia sesión nuevamente para enviar archivos.")
        require(path.startsWith("$userId/")) { "El archivo debe guardarse en la carpeta del usuario autenticado." }
        supabase.storage.from(CHAT_ATTACHMENTS_BUCKET).upload(path, bytes) {
            upsert = false
            this.contentType = ContentType.parse(contentType)
        }
        path
    }

    override suspend fun createChatAttachmentSignedUrl(
        path: String,
        expiresInSeconds: Long
    ): Result<String> = repositorySafeCall {
        require(expiresInSeconds > 0) { "La duración del enlace debe ser positiva." }
        supabase.storage.from(CHAT_ATTACHMENTS_BUCKET)
            .createSignedUrl(path, expiresInSeconds.seconds)
    }

    override suspend fun deleteChatAttachment(path: String): Result<Unit> = repositorySafeCall {
        supabase.storage.from(CHAT_ATTACHMENTS_BUCKET).delete(path)
        Unit
    }

    private fun isAllowedChatMimeType(mimeType: String): Boolean =
        mimeType.startsWith("image/") || mimeType.startsWith("video/") || mimeType.startsWith("audio/") ||
            mimeType in setOf(
                "application/pdf",
                "application/msword",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.ms-excel",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.ms-powerpoint",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                "text/plain"
            )

    private companion object {
        const val IMAGES_BUCKET = "camellando-images"
        const val CV_BUCKET = "provider-cvs"
        const val CHAT_ATTACHMENTS_BUCKET = "chat-attachments"
        const val PDF_CONTENT_TYPE = "application/pdf"
        const val MAX_CHAT_ATTACHMENT_BYTES = 20 * 1024 * 1024
    }
}
