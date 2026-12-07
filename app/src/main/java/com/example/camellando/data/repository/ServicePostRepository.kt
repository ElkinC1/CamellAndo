package com.example.camellando.data.repository

import com.example.camellando.data.model.PostComment
import com.example.camellando.data.model.PostCommentLike
import com.example.camellando.data.model.PostImage
import com.example.camellando.data.model.PostLike
import com.example.camellando.data.model.ServicePost
import com.example.camellando.data.model.ServicePostStatus

interface ServicePostRepository {
    suspend fun getFeed(): Result<List<ServicePost>>
    suspend fun getPost(postId: String): Result<ServicePost>
    suspend fun getPostsByProvider(providerId: String): Result<List<ServicePost>>
    suspend fun createPost(
        providerId: String,
        title: String?,
        description: String?,
        category: String,
        priceCents: Long?
    ): Result<ServicePost>
    suspend fun updatePost(post: ServicePost): Result<ServicePost>
    suspend fun updatePostStatus(postId: String, status: ServicePostStatus): Result<Unit>
    suspend fun addPostImage(postId: String, storagePath: String, position: Int): Result<PostImage>
    suspend fun getPostImages(postId: String): Result<List<PostImage>>
    suspend fun deletePostImage(imageId: String): Result<Unit>
    suspend fun deletePost(postId: String): Result<Unit>

    suspend fun getPostLikes(postId: String): Result<List<PostLike>>
    suspend fun addPostLike(postId: String, userId: String): Result<PostLike>
    suspend fun removePostLike(postId: String, userId: String): Result<Unit>

    suspend fun getPostComments(postId: String): Result<List<PostComment>>
    suspend fun addPostComment(
        postId: String,
        userId: String,
        content: String,
        parentCommentId: String? = null
    ): Result<PostComment>
    suspend fun updatePostComment(commentId: String, content: String): Result<PostComment>
    suspend fun deletePostComment(commentId: String): Result<Unit>

    suspend fun getCommentLikes(commentIds: List<String>): Result<List<PostCommentLike>>
    suspend fun addCommentLike(commentId: String, userId: String): Result<PostCommentLike>
    suspend fun removeCommentLike(commentId: String, userId: String): Result<Unit>
}
