package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.automation.ShipOperations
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
    private val operations: ShipOperations,
) {
    suspend fun getMyContracts(
        token: String,
        page: Int,
    ): ContractsResponse =
        contractsApi
            .getContracts(prepareToken(token), page, MAX_PAGE_SIZE)
            .awaitSingle()

    suspend fun acceptNewContract(
        contractId: String,
        token: String,
    ): Contract =
        operations.changingContracts(token) {
            contractsApi
                .acceptContract(contractId, prepareToken(token))
                .awaitSingle()
                .data
                .contract
        }

    suspend fun deliverCargoForContract(
        contractId: String,
        token: String,
        deliverRequest: DeliverContractRequest,
    ): Contract {
        val delivered =
            operations.changingContracts(token) {
                contractsApi
                    .deliverContract(contractId, prepareToken(token), deliverRequest)
                    .awaitSingle()
                    .data
                    .contract
            }
        return if (shouldFulfilled(delivered)) fulfillContract(contractId, token) else delivered
    }

    suspend fun fulfillContract(
        contractId: String,
        token: String,
    ): Contract =
        operations.changingContracts(token) {
            contractsApi
                .fulfillContract(contractId, prepareToken(token))
                .awaitSingle()
                .data
                .contract
        }

    private fun shouldFulfilled(contract: Contract): Boolean =
        contract.terms.deliver
            .takeIf { !it.isNullOrEmpty() }
            ?.all { deliver -> deliver.unitsFulfilled >= deliver.unitsRequired }
            ?: false
}
