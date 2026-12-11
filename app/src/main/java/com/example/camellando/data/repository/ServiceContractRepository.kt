package com.example.camellando.data.repository

import com.example.camellando.data.model.ServiceContract

interface ServiceContractRepository {
    suspend fun getContractsForUser(userId: String): Result<List<ServiceContract>>
    suspend fun getContract(contractId: String): Result<ServiceContract>
    suspend fun createContract(
        clientId: String,
        providerId: String,
        agreedPriceCents: Long,
        servicePostId: String? = null,
        acceptedOfferId: String? = null
    ): Result<ServiceContract>
    suspend fun requestContractResolution(
        contractId: String,
        clientId: String,
        requestType: String,
        rating: Int? = null,
        review: String? = null
    ): Result<ServiceContract>

    suspend fun respondToContractResolution(
        contractId: String,
        providerId: String,
        accepted: Boolean,
        responseReason: String? = null
    ): Result<ServiceContract>
}
