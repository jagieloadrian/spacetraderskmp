package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.generated.apis.ContractsApi
import com.anjo.spacetradersservice.generated.models.Contract
import com.anjo.spacetradersservice.generated.models.ContractsResponse
import com.anjo.spacetradersservice.generated.models.DeliverContractRequest
import com.anjo.spacetradersservice.utils.Constants.MAX_PAGE_SIZE
import com.anjo.spacetradersservice.utils.prepareToken
import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.stereotype.Service

@Service
class ContractsService(
    private val contractsApi: ContractsApi,
) {
    suspend fun getMyContracts(
        token: String,
        page: Int,
    ): ContractsResponse =
        contractsApi
            .getContracts(prepareToken(token), page, MAX_PAGE_SIZE)
            .awaitSingle()

    suspend fun getMyContract(
        contractId: String,
        token: String,
    ): Contract =
        contractsApi
            .getContract(contractId, prepareToken(token))
            .awaitSingle()
            .data

    suspend fun acceptNewContract(
        contractId: String,
        token: String,
    ): Contract =
        contractsApi
            .acceptContract(contractId, prepareToken(token))
            .awaitSingle()
            .data
            .contract

    suspend fun deliverCargoForContract(
        contractId: String,
        token: String,
        deliverRequest: DeliverContractRequest,
    ): Contract {
        val delivered =
            contractsApi
                .deliverContract(contractId, prepareToken(token), deliverRequest)
                .awaitSingle()
                .data
                .contract
        return if (shouldFulfilled(delivered)) fulfillContract(contractId, token) else delivered
    }

    suspend fun fulfillContract(
        contractId: String,
        token: String,
    ): Contract =
        contractsApi
            .fulfillContract(contractId, prepareToken(token))
            .awaitSingle()
            .data
            .contract

    private fun shouldFulfilled(contract: Contract): Boolean =
        contract.terms.deliver
            .takeIf { !it.isNullOrEmpty() }
            ?.all { deliver -> deliver.unitsFulfilled >= deliver.unitsRequired }
            ?: false
}
