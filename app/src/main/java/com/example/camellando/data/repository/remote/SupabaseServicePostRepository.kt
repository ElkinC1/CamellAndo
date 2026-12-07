package com.example.camellando.data.repository.remote

import com.example.camellando.data.model.PostComment
import com.example.camellando.data.model.PostCommentLike
import com.example.camellando.data.model.PostImage
import com.example.camellando.data.model.PostLike
import com.example.camellando.data.model.ServicePost
import com.example.camellando.data.model.ServicePostStatus
import com.example.camellando.data.model.dto.CreatePostCommentDto
import com.example.camellando.data.model.dto.CreatePostCommentLikeDto
import com.example.camellando.data.model.dto.CreatePostImageDto
import com.example.camellando.data.model.dto.CreatePostLikeDto
import com.example.camellando.data.model.dto.CreateServicePostDto
import com.example.camellando.data.model.dto.PostCommentDto
import com.example.camellando.data.model.dto.PostCommentLikeDto
import com.example.camellando.data.model.dto.PostImageDto
import com.example.camellando.data.model.dto.PostLikeDto
import com.example.camellando.data.model.dto.ServicePostDto
import com.example.camellando.data.model.mapper.toDomain
import com.example.camellando.data.repository.ServicePostRepository
import com.example.camellando.data.repository.repositorySafeCall
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import javax.inject.Inject

class SupabaseServicePostRepository @Inject constructor(
    private val supabase: SupabaseClient
) : ServicePostRepository {

    override suspend fun getFeed(): Result<List<ServicePost>> = repositorySafeCall {
        supabase.from("service_posts")
            .select {
                filter { eq("status", ServicePostStatus.OPEN.name) }
            }
            .decodeList<ServicePostDto>()
            .map { it.toDomain() }
    }

    override suspend fun getPost(postId: String): Result<ServicePost> = repositorySafeCall {
        supabase.from("service_posts")
            .select { filter { eq("id", postId) } }
            .decodeSingle<ServicePostDto>()
            .toDomain()
    }

    override suspend fun getPostsByProvider(providerId: String): Result<List<ServicePost>> =
        repositorySafeCall {
            supabase.from("service_posts")
                .select { filter { eq("provider_id", providerId) } }
                .decodeList<ServicePostDto>()
                .map { it.toDomain() }
        }

    override suspend fun createPost(
        providerId: String,
        title: String?,
        description: String?,
        category: String,
        priceCents: Long?
    ): Result<ServicePost> = repositorySafeCall {
        val dto = CreateServicePostDto(
            providerId = providerId,
            title = title,
            description = description,
            category = category,
            price = priceCents?.div(100.0),
            currency = "USD",
            status = ServicePostStatus.OPEN.name
        )

        supabase.from("service_posts")
            .insert(dto) { select() }
            .decodeSingle<ServicePostDto>()
            .toDomain()
    }

    override suspend fun updatePost(post: ServicePost): Result<ServicePost> =
        repositorySafeCall {
            supabase.from("service_posts").update({
                set("title", post.title)
                set("description", post.description)
                set("category", post.category)
                set("price", post.priceCents?.div(100.0))
                set("currency", post.currency)
                set("status", post.status.name)
            }) {
                filter { eq("id", post.id) }
                select()
            }.decodeSingle<ServicePostDto>().toDomain()
        }

    override suspend fun updatePostStatus(
        postId: String,
        status: ServicePostStatus
    ): Result<Unit> = repositorySafeCall {
        supabase.from("service_posts").update({
            set("status", status.name)
        }) {
            filter { eq("id", postId) }
        }
        Unit
    }

    override suspend fun addPostImage(
        postId: String,
        storagePath: String,
        position: Int
    ): Result<PostImage> = repositorySafeCall {
        val dto = CreatePostImageDto(
            postId = postId,
            storagePath = storagePath,
            position = position
        )
        supabase.from("post_images")
            .insert(dto) { select() }
            .decodeSingle<PostImageDto>()
            .toDomain()
    }

    override suspend fun getPostImages(postId: String): Result<List<PostImage>> =
        repositorySafeCall {
            supabase.from("post_images")
                .select { filter { eq("post_id", postId) } }
                .decodeList<PostImageDto>()
                .map { it.toDomain() }
        }

    override suspend fun deletePostImage(imageId: String): Result<Unit> = repositorySafeCall {
        supabase.from("post_images").delete {
            filter { eq("id", imageId) }
        }
        Unit
    }

    override suspend fun deletePost(postId: String): Result<Unit> = repositorySafeCall {
        supabase.from("service_posts").delete {
            filter { eq("id", postId) }
        }
        Unit
    }

    override suspend fun getPostLikes(postId: String): Result<List<PostLike>> = repositorySafeCall {
        supabase.from("post_likes")
            .select { filter { eq("post_id", postId) } }
            .decodeList<PostLikeDto>()
            .map { it.toDomain() }
    }

    override suspend fun addPostLike(postId: String, userId: String): Result<PostLike> = repositorySafeCall {
        val existing = supabase.from("post_likes")
            .select {
                filter {
                    eq("post_id", postId)
                    eq("user_id", userId)
                }
            }
            .decodeList<PostLikeDto>()
            .firstOrNull()

        if (existing != null) {
            existing.toDomain()
        } else {
            val dto = CreatePostLikeDto(postId = postId, userId = userId)
            supabase.from("post_likes")
                .insert(dto) { select() }
                .decodeSingle<PostLikeDto>()
                .toDomain()
        }
    }

    override suspend fun removePostLike(postId: String, userId: String): Result<Unit> = repositorySafeCall {
        supabase.from("post_likes").delete {
            filter {
                eq("post_id", postId)
                eq("user_id", userId)
            }
        }
        Unit
    }

    override suspend fun getPostComments(postId: String): Result<List<PostComment>> = repositorySafeCall {
        supabase.from("post_comments")
            .select { filter { eq("post_id", postId) } }
            .decodeList<PostCommentDto>()
            .map { it.toDomain() }
            .sortedBy { it.createdAt }
    }

    override suspend fun addPostComment(
        postId: String,
        userId: String,
        content: String,
        parentCommentId: String?
    ): Result<PostComment> = repositorySafeCall {
        val dto = CreatePostCommentDto(
            postId = postId,
            userId = userId,
            parentCommentId = parentCommentId,
            content = content.trim()
        )
        supabase.from("post_comments")
            .insert(dto) { select() }
            .decodeSingle<PostCommentDto>()
            .toDomain()
    }

    override suspend fun updatePostComment(commentId: String, content: String): Result<PostComment> =
        repositorySafeCall {
            supabase.from("post_comments").update({
                set("content", content.trim())
            }) {
                filter { eq("id", commentId) }
                select()
            }.decodeSingle<PostCommentDto>().toDomain()
        }

    override suspend fun deletePostComment(commentId: String): Result<Unit> = repositorySafeCall {
        // Eliminar primero posibles respuestas hijas para evitar errores si no hay ON DELETE CASCADE
        runCatching {
            supabase.from("post_comments").delete {
                filter { eq("parent_comment_id", commentId) }
            }
        }
        supabase.from("post_comments").delete {
            filter { eq("id", commentId) }
        }
        Unit
    }

    override suspend fun getCommentLikes(commentIds: List<String>): Result<List<PostCommentLike>> =
        repositorySafeCall {
            if (commentIds.isEmpty()) return@repositorySafeCall emptyList()
            supabase.from("comment_likes")
                .select {
                    filter { isIn("comment_id", commentIds) }
                }
                .decodeList<PostCommentLikeDto>()
                .map { it.toDomain() }
        }

    override suspend fun addCommentLike(commentId: String, userId: String): Result<PostCommentLike> =
        repositorySafeCall {
            val existing = supabase.from("comment_likes")
                .select {
                    filter {
                        eq("comment_id", commentId)
                        eq("user_id", userId)
                    }
                }
                .decodeList<PostCommentLikeDto>()
                .firstOrNull()

            if (existing != null) {
                existing.toDomain()
            } else {
                val dto = CreatePostCommentLikeDto(commentId = commentId, userId = userId)
                supabase.from("comment_likes")
                    .insert(dto) { select() }
                    .decodeSingle<PostCommentLikeDto>()
                    .toDomain()
            }
        }

    override suspend fun removeCommentLike(commentId: String, userId: String): Result<Unit> =
        repositorySafeCall {
            supabase.from("comment_likes").delete {
                filter {
                    eq("comment_id", commentId)
                    eq("user_id", userId)
                }
            }
            Unit
        }
}
