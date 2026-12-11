package com.example.camellando.data.repository.remote

import com.example.camellando.data.model.ServiceContract
import com.example.camellando.data.model.ServiceContractStatus
import com.example.camellando.data.model.dto.CreateServiceContractDto
import com.example.camellando.data.model.dto.ServiceContractDto
import com.example.camellando.data.model.mapper.toDomain
import com.example.camellando.data.repository.ServiceContractRepository
import com.example.camellando.data.repository.repositorySafeCall
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

class SupabaseServiceContractRepository @Inject constructor(
    private val supabase: SupabaseClient
) : ServiceContractRepository {

    override suspend fun getContractsForUser(userId: String): Result<List<ServiceContract>> =
        repositorySafeCall {
            val asClient = supabase.from("service_contracts").select {
                filter { eq("client_id", userId) }
            }.decodeList<ServiceContractDto>()
            val asProvider = supabase.from("service_contracts").select {
                filter { eq("provider_id", userId) }
            }.decodeList<ServiceContractDto>()
            (asClient + asProvider).distinctBy { it.id }.map { it.toDomain() }
        }

    override suspend fun getContract(contractId: String): Result<ServiceContract> =
        repositorySafeCall {
            supabase.from("service_contracts").select {
                filter { eq("id", contractId) }
            }.decodeSingle<ServiceContractDto>().toDomain()
        }

    override suspend fun createContract(
        clientId: String,
        providerId: String,
        agreedPriceCents: Long,
        servicePostId: String?,
        acceptedOfferId: String?
    ): Result<ServiceContract> = repositorySafeCall {
        val clientContracts = getContractsForUser(clientId).getOrElse { throw it }
        require(clientContracts.count { it.status == ServiceContractStatus.IN_PROGRESS } < MAX_ACTIVE_CONTRACTS) {
            "Ya tienes 3 contratos activos. Finaliza o cancela uno antes de aceptar otro."
        }

        val providerContracts = getContractsForUser(providerId).getOrElse { throw it }
        require(providerContracts.count { it.status == ServiceContractStatus.IN_PROGRESS } < MAX_ACTIVE_CONTRACTS) {
            "Este prestador ya tiene 3 contratos activos y no puede aceptar otro por ahora."
        }

        val dto = CreateServiceContractDto(
            servicePostId = servicePostId,
            acceptedOfferId = acceptedOfferId,
            clientId = clientId,
            providerId = providerId,
            agreedPrice = agreedPriceCents / 100.0,
            currency = "USD",
            status = ServiceContractStatus.IN_PROGRESS.name
        )
        supabase.from("service_contracts")
            .insert(dto) { select() }
            .decodeSingle<ServiceContractDto>()
            .toDomain()
    }

    override suspend fun requestContractResolution(
        contractId: String,
        clientId: String,
        requestType: String,
        rating: Int?,
        review: String?
    ): Result<ServiceContract> = repositorySafeCall {
        require(supabase.auth.currentUserOrNull()?.id == clientId) {
            "La sesión autenticada no coincide con el contratador."
        }
        require(requestType == "COMPLETION" || requestType == "CANCELLATION") {
            "El tipo de solicitud no es válido."
        }
        require(requestType != "COMPLETION" || (rating != null && rating in 1..5)) {
            "Debes calificar el servicio antes de solicitar su finalización."
        }
        supabase.postgrest.rpc(
            "request_contract_resolution",
            buildJsonObject {
                put("p_contract_id", contractId)
                put("p_resolution_type", requestType)
                put("p_rating", rating?.let { JsonPrimitive(it) } ?: JsonNull)
                put("p_review", review?.let { JsonPrimitive(it) } ?: JsonNull)
            }
        ).decodeAs<ServiceContractDto>().toDomain()
    }

    override suspend fun respondToContractResolution(
        contractId: String,
        providerId: String,
        accepted: Boolean,
        responseReason: String?
    ): Result<ServiceContract> = repositorySafeCall {
        require(supabase.auth.currentUserOrNull()?.id == providerId) {
            "La sesión autenticada no coincide con el prestador."
        }
        if (!accepted) require(!responseReason.isNullOrBlank()) {
            "Indica el motivo para declinar la solicitud."
        }
        supabase.postgrest.rpc(
            "respond_to_contract_resolution",
            buildJsonObject {
                put("p_contract_id", contractId)
                put("p_accepted", accepted)
                put("p_response_reason", responseReason?.trim()?.let { JsonPrimitive(it) } ?: JsonNull)
            }
        ).decodeAs<ServiceContractDto>().toDomain()
    }
}

private const val MAX_ACTIVE_CONTRACTS = 3
