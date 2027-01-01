package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.automation.GameSamples.contract
import com.anjo.spacetradersservice.automation.GameSamples.map
import com.anjo.spacetradersservice.automation.GameSamples.market
import com.anjo.spacetradersservice.automation.GameSamples.ship
import com.anjo.spacetradersservice.generated.apis.ContractsApi
import com.anjo.spacetradersservice.generated.apis.FleetApi
import com.anjo.spacetradersservice.generated.models.ContractsResponse
import com.anjo.spacetradersservice.generated.models.Meta
import io.kotest.assertions.throwables.shouldThrow
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import reactor.core.publisher.Mono

class ShipOperationsTest {
    private class Refuelled : RuntimeException()

    private val fleetApi = mockk<FleetApi>()
    private val contractsApi = mockk<ContractsApi>()
    private val atlas = mockk<SystemAtlas>()
    private val operations = ShipOperations(fleetApi, contractsApi, mockk(), mockk(), atlas)

    init {
        val station = TradingPost(map.waypoints.first { it.symbol == ORE_MARKET }, market(ORE_MARKET, exports = listOf("FUEL")))
        coEvery { atlas.map("X1-T") } returns SystemMap(map.waypoints, listOf(station))
        every { fleetApi.dockShip(any(), any()) } returns Mono.error(Refuelled())
        every { fleetApi.orbitShip(any(), any()) } returns Mono.error(IllegalStateException("departure"))
    }

    @Test
    fun `should refuel a small tank when it is more than half empty`() =
        runTest {
            // when
            depart(fuel = 5, capacity = 80)

            // then
            verify(exactly = 1) { fleetApi.dockShip("SHIP-1", any()) }
        }

    @Test
    fun `should refuel when the tank does not cover the flight`() =
        runTest {
            // when
            depart(fuel = 80, capacity = 100)

            // then
            verify(exactly = 1) { fleetApi.dockShip("SHIP-1", any()) }
        }

    @Test
    fun `should not refuel when the tank is almost full and covers the flight`() =
        runTest {
            // when
            depart(fuel = 350, capacity = 400)

            // then
            verify(exactly = 0) { fleetApi.dockShip(any(), any()) }
            verify(exactly = 1) { fleetApi.orbitShip("SHIP-1", any()) }
        }

    @Test
    fun `should read the contracts again only when one of them changed`() =
        runTest {
            // given
            val accepted = contract()
            every { contractsApi.getContracts(any(), any(), any()) } returns Mono.just(ContractsResponse(listOf(accepted), Meta(1, 1, 20)))
            every { contractsApi.fulfillContract(accepted.id, any()) } returns Mono.error(IllegalStateException("no answer"))
            repeat(3) { operations.contracts(TOKEN) }
            verify(exactly = 1) { contractsApi.getContracts(any(), any(), any()) }

            // when
            shouldThrow<IllegalStateException> { operations.fulfill(accepted, TOKEN) }
            operations.contracts(TOKEN)

            // then
            verify(exactly = 2) { contractsApi.getContracts(any(), any(), any()) }
        }

    private suspend fun depart(
        fuel: Int,
        capacity: Int,
    ) = runCatching { operations.travel(ship(at = ORE_MARKET, fuel = fuel, fuelCapacity = capacity), IRON_MARKET, TOKEN) }
}
