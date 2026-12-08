package com.example.camellando.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.repository.ContractReviewRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.ServicePostRepository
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
import java.util.Locale
import javax.inject.Inject

data class SearchProviderItem(
    val id: String,
    val name: String,
    val profession: String,
    val categories: List<String>,
    val rating: Float,
    val reviewCount: Int,
    val priceRange: String,
    val priceTier: String,
    val city: String,
    val isActive: Boolean
)

data class SearchUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val selectedFilter: String = "Todos",
    val priceRange: String = "$ - $$$",
    val allProviders: List<SearchProviderItem> = emptyList(),
    val filteredProviders: List<SearchProviderItem> = emptyList(),
    val errorMessage: String? = null
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val servicePostRepository: ServicePostRepository,
    private val contractReviewRepository: ContractReviewRepository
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
                    return@withContext Result.failure<List<SearchProviderItem>>(
                        providersRes.exceptionOrNull() ?: Exception("Error al cargar proveedores")
                    )
                }

                val providers = providersRes.getOrDefault(emptyList())
                val feedPosts = servicePostRepository.getFeed().getOrDefault(emptyList())
                val postsByProvider = feedPosts.groupBy { it.providerId }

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
                Result.success(items)
            }

            if (result.isSuccess) {
                val items = result.getOrThrow()
                _uiState.update { state ->
                    val filtered = applyFilters(items, state.query, state.selectedFilter, state.priceRange)
                    state.copy(
                        isLoading = false,
                        allProviders = items,
                        filteredProviders = filtered,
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
                filteredProviders = applyFilters(state.allProviders, query, state.selectedFilter, state.priceRange)
            )
        }
    }

    fun onFilterSelected(filter: String) {
        _uiState.update { state ->
            state.copy(
                selectedFilter = filter,
                filteredProviders = applyFilters(state.allProviders, state.query, filter, state.priceRange)
            )
        }
    }

    fun onPriceRangeChanged(priceRange: String) {
        _uiState.update { state ->
            state.copy(
                priceRange = priceRange,
                filteredProviders = applyFilters(state.allProviders, state.query, state.selectedFilter, priceRange)
            )
        }
    }

    private fun applyFilters(
        providers: List<SearchProviderItem>,
        query: String,
        selectedFilter: String,
        priceRange: String
    ): List<SearchProviderItem> {
        val q = query.trim().lowercase(Locale.getDefault())
        return providers.filter { item ->
            val matchesQuery = q.isBlank() ||
                item.name.lowercase(Locale.getDefault()).contains(q) ||
                item.profession.lowercase(Locale.getDefault()).contains(q) ||
                item.city.lowercase(Locale.getDefault()).contains(q) ||
                item.categories.any { it.lowercase(Locale.getDefault()).contains(q) }

            val matchesCategory = selectedFilter == "Todos" ||
                item.profession.contains(selectedFilter, ignoreCase = true) ||
                item.categories.any { it.contains(selectedFilter, ignoreCase = true) }

            val matchesPrice = priceRange == "$ - $$$" || item.priceTier == priceRange
            matchesQuery && matchesCategory && matchesPrice
        }
    }
}
