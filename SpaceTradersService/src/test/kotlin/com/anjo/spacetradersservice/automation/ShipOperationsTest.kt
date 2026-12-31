package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.automation.GameSamples.map
import com.anjo.spacetradersservice.automation.GameSamples.market
import com.anjo.spacetradersservice.automation.GameSamples.ship
import com.anjo.spacetradersservice.generated.apis.FleetApi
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
    private val atlas = mockk<SystemAtlas>()
    private val operations = ShipOperations(fleetApi, mockk(), mockk(), mockk(), atlas)

    init {
        val station = TradingPost(map.waypoints.first { it.symbol == ORE_MARKET }, market(ORE_MARKET, exports = listOf("FUEL")))
        coEvery { atlas.map("X1-T") } returns SystemMap(map.waypoints, listOf(station))
        every { fleetApi.dockShip(any(), any()) } returns Mono.error(Refuelled())
        every { fleetApi.orbitShip(any(), any()) } returns Mono.error(IllegalStateException("departure"))
    }

    @Test
    fun `should refuel a small tank when it is more than half empty`() =
        runTest {
            depart(fuel = 5, capacity = 80)
            verify(exactly = 1) { fleetApi.dockShip("SHIP-1", any()) }
        }

    @Test
    fun `should refuel when the tank does not cover the flight`() =
        runTest {
            depart(fuel = 80, capacity = 100)
            verify(exactly = 1) { fleetApi.dockShip("SHIP-1", any()) }
        }

    @Test
    fun `should not refuel when the tank is almost full and covers the flight`() =
        runTest {
            depart(fuel = 350, capacity = 400)
            verify(exactly = 0) { fleetApi.dockShip(any(), any()) }
        }

    private suspend fun depart(
        fuel: Int,
        capacity: Int,
    ) = runCatching { operations.travel(ship(at = ORE_MARKET, fuel = fuel, fuelCapacity = capacity), IRON_MARKET, TOKEN) }
}
