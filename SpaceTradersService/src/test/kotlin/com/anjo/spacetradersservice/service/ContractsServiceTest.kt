package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.automation.GameSamples.contract
import com.anjo.spacetradersservice.automation.ShipOperations
import com.anjo.spacetradersservice.automation.TOKEN
import com.anjo.spacetradersservice.generated.apis.ContractsApi
import com.anjo.spacetradersservice.generated.apis.FleetApi
import com.anjo.spacetradersservice.generated.models.ContractsResponse
import com.anjo.spacetradersservice.generated.models.DeliverContractRequest
import com.anjo.spacetradersservice.generated.models.Meta
import io.kotest.assertions.throwables.shouldThrow
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import reactor.core.publisher.Mono
import kotlin.test.Test

class ContractsServiceTest {
    private class Answered : RuntimeException()

    private val fleetApi = mockk<FleetApi>()
    private val contractsApi = mockk<ContractsApi>()
    private val bots = ShipOperations(fleetApi, contractsApi, mockk(), mockk(), mockk())
    private val service = ContractsService(contractsApi, bots)
    private val fleet = FleetService(fleetApi, bots)

    init {
        every { contractsApi.getContracts(any(), any(), any()) } returns Mono.just(ContractsResponse(listOf(contract()), Meta(1, 1, 20)))
        every { contractsApi.acceptContract(any(), any()) } returns Mono.error(Answered())
        every { contractsApi.deliverContract(any(), any(), any()) } returns Mono.error(Answered())
        every { contractsApi.fulfillContract(any(), any()) } returns Mono.error(Answered())
        every { fleetApi.negotiateContract(any(), any()) } returns Mono.error(Answered())
    }

    @Test
    fun `should show the bots a fresh contract when the player changes one`() =
        runTest {
            // given
            val changes =
                listOf<suspend () -> Unit>(
                    { service.acceptNewContract("contract", TOKEN) },
                    { service.deliverCargoForContract("contract", TOKEN, DeliverContractRequest("SHIP-1", "IRON", 1)) },
                    { service.fulfillContract("contract", TOKEN) },
                    { fleet.negotiateContract("SHIP-1", TOKEN) },
                )
            bots.contracts(TOKEN)

            // when
            changes.forEach { change ->
                shouldThrow<Answered> { change() }
                bots.contracts(TOKEN)
            }

            // then
            verify(exactly = 1 + changes.size) { contractsApi.getContracts(any(), any(), any()) }
        }
}
