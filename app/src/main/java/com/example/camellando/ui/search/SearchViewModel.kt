package com.example.camellando.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.repository.ContractReviewRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServicePostRepository
import com.example.camellando.data.repository.StorageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale
import javax.inject.Inject

data class SearchProviderItem(
    val id: String,
    val name: String,
    val avatarUrl: String? = null,
    val profession: String,
    val categories: List<String>,
    val rating: Float,
    val reviewCount: Int,
    val priceRange: String,
    val priceTier: String,
    val city: String,
    val isActive: Boolean
)

data class SearchPostItem(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val providerId: String,
    val providerName: String,
    val providerProfession: String,
    val city: String,
    val priceLabel: String,
    val priceTier: String
)

data class SearchUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val selectedFilter: String = "Todos",
    val priceRange: String = "$ - $$$",
    val allProviders: List<SearchProviderItem> = emptyList(),
    val filteredProviders: List<SearchProviderItem> = emptyList(),
    val allPosts: List<SearchPostItem> = emptyList(),
    val filteredPosts: List<SearchPostItem> = emptyList(),
    val errorMessage: String? = null
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val servicePostRepository: ServicePostRepository,
    private val contractReviewRepository: ContractReviewRepository,
    private val storageRepository: StorageRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        cargarProveedores()
    }

    fun cargarProveedores() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val providersRes = profileRepository.getProviders()
                if (providersRes.isFailure) {
                    return@withContext Result.failure<Pair<List<SearchProviderItem>, List<SearchPostItem>>>(
                        providersRes.exceptionOrNull() ?: Exception("Error al cargar proveedores")
                    )
                }

                val providers = providersRes.getOrDefault(emptyList())
                val feedPosts = servicePostRepository.getFeed().getOrDefault(emptyList())
                val postsByProvider = feedPosts.groupBy { it.providerId }
                val profilesById = providers.associateBy { it.id }
                val postItems = feedPosts.map { post ->
                    val profile = profilesById[post.providerId]
                    val priceCents = post.priceCents?.takeIf { it > 0 }
                    val priceTier = when {
                        priceCents == null -> "$"
                        priceCents <= 3_500L -> "$ - $$"
                        else -> "$$ - $$$"
                    }
                    SearchPostItem(
                        id = post.id,
                        title = post.title?.ifBlank { null } ?: post.category,
                        description = post.description.orEmpty()
                            .replace(Regex("\\n?Cobro:\\s*[^\\n]+", RegexOption.IGNORE_CASE), "")
                            .trim(),
                        category = post.category,
                        providerId = post.providerId,
                        providerName = profile?.displayName?.ifBlank { null } ?: "Proveedor",
                        providerProfession = profile?.occupation?.ifBlank { null }
                            ?: profile?.bio?.ifBlank { null }
                            ?: post.category,
                        city = profile?.location?.ifBlank { null } ?: "Ecuador",
                        priceLabel = priceCents?.let { "\$${it / 100}" } ?: "A cotizar",
                        priceTier = priceTier
                    )
                }

                val items = coroutineScope {
                    providers.map { profile ->
                        async {
                            val reviews = contractReviewRepository.getReviewsForUser(profile.id)
                                .getOrDefault(emptyList())
                            val avgRating = if (reviews.isNotEmpty()) {
                                reviews.map { it.rating }.average().toFloat()
                            } else {
                                0f
                            }
                            val providerPosts = postsByProvider[profile.id].orEmpty()
                            val prices = providerPosts.mapNotNull { it.priceCents }.filter { it > 0 }
                            val priceLabel = if (prices.isNotEmpty()) {
                                val min = prices.min() / 100
                                val max = prices.max() / 100
                                if (min == max) "$$min" else "$$min - $$max"
                            } else {
                                "A cotizar"
                            }
                            val maxPriceDollars = (prices.maxOrNull() ?: 0L) / 100.0
                            val priceTier = when {
                                maxPriceDollars <= 0.0 -> "$"
                                maxPriceDollars <= 35.0 -> "$ - $$"
                                else -> "$$ - $$$"
                            }
                            val categories = (listOfNotNull(profile.bio?.takeIf { it.isNotBlank() }) +
                                providerPosts.map { it.category })
                                .distinct()

                            SearchProviderItem(
                                id = profile.id,
                                name = profile.displayName.ifBlank { "Proveedor" },
                                avatarUrl = profile.avatarPath?.takeIf { it.isNotBlank() }?.let {
                                    storageRepository.getPublicImageUrl(it)
                                },
                                profession = profile.occupation?.ifBlank { null }
                                    ?: profile.bio?.ifBlank { null }
                                    ?: providerPosts.firstOrNull()?.category
                                    ?: "Servicios generales",
                                categories = categories,
                                rating = avgRating,
                                reviewCount = reviews.size,
                                priceRange = priceLabel,
                                priceTier = priceTier,
                                city = profile.location?.ifBlank { null } ?: "Ecuador",
                                isActive = profile.accountStatus.name == "ACTIVE"
                            )
                        }
                    }.awaitAll()
                }
                Result.success(items to postItems)
            }

            if (result.isSuccess) {
                val (items, postItems) = result.getOrThrow()
                _uiState.update { state ->
                    val filteredProviders = filterProviders(
                        items, state.query, state.selectedFilter, state.priceRange
                    )
                    val filteredPosts = filterPosts(
                        postItems, state.query, state.selectedFilter, state.priceRange
                    )
                    state.copy(
                        isLoading = false,
                        allProviders = items,
                        filteredProviders = filteredProviders,
                        allPosts = postItems,
                        filteredPosts = filteredPosts,
                        errorMessage = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = result.exceptionOrNull()?.localizedMessage
                            ?: "No se pudieron cargar los proveedores."
                    )
                }
            }
        }
    }

    fun onQueryChanged(query: String) {
        _uiState.update { state ->
            state.copy(
                query = query,
                filteredProviders = filterProviders(
                    state.allProviders, query, state.selectedFilter, state.priceRange
                ),
                filteredPosts = filterPosts(state.allPosts, query, state.selectedFilter, state.priceRange)
            )
        }
    }

    fun onFilterSelected(filter: String) {
        _uiState.update { state ->
            state.copy(
                selectedFilter = filter,
                filteredProviders = filterProviders(
                    state.allProviders, state.query, filter, state.priceRange
                ),
                filteredPosts = filterPosts(state.allPosts, state.query, filter, state.priceRange)
            )
        }
    }

    fun onPriceRangeChanged(priceRange: String) {
        _uiState.update { state ->
            state.copy(
                priceRange = priceRange,
                filteredProviders = filterProviders(
                    state.allProviders, state.query, state.selectedFilter, priceRange
                ),
                filteredPosts = filterPosts(state.allPosts, state.query, state.selectedFilter, priceRange)
            )
        }
    }

    private fun filterProviders(
        providers: List<SearchProviderItem>,
        query: String,
        selectedFilter: String,
        priceRange: String
    ): List<SearchProviderItem> {
        val queryTerms = normalizeSearchText(query).split(Regex("\\s+")).filter(String::isNotBlank)
        return providers.filter { item ->
            val searchableText = normalizeSearchText(
                listOf(item.name, item.profession, item.city)
                    .plus(item.categories)
                    .joinToString(" ")
            )
            val matchesQuery = queryTerms.all { term -> searchableText.contains(term) }

            val normalizedFilter = normalizeSearchText(selectedFilter)
            val matchesCategory = selectedFilter == "Todos" ||
                normalizeSearchText(item.profession).contains(normalizedFilter) ||
                item.categories.any { normalizeSearchText(it).contains(normalizedFilter) }

            val matchesPrice = priceRange == "$ - $$$" || item.priceTier == priceRange
            matchesQuery && matchesCategory && matchesPrice
        }
    }

    private fun filterPosts(
        posts: List<SearchPostItem>,
        query: String,
        selectedFilter: String,
        priceRange: String
    ): List<SearchPostItem> {
        val queryTerms = searchTerms(query)
        val normalizedFilter = normalizeSearchText(selectedFilter)
        return posts.filter { post ->
            val searchableText = normalizeSearchText(
                listOf(
                    post.title,
                    post.description,
                    post.category,
                    post.providerName,
                    post.providerProfession,
                    post.city
                ).joinToString(" ")
            )
            val matchesQuery = queryTerms.all { term -> searchableText.contains(term) }
            val matchesCategory = selectedFilter == "Todos" ||
                normalizeSearchText(post.category).contains(normalizedFilter) ||
                normalizeSearchText(post.providerProfession).contains(normalizedFilter)
            val matchesPrice = priceRange == "$ - $$$" || post.priceTier == priceRange
            matchesQuery && matchesCategory && matchesPrice
        }
    }

    private fun searchTerms(query: String): List<String> =
        normalizeSearchText(query).split(Regex("\\s+")).filter(String::isNotBlank)

    private fun normalizeSearchText(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.ROOT)
            .trim()
}
