package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.automation.GameSamples.contract
import com.anjo.spacetradersservice.automation.GameSamples.crossing
import com.anjo.spacetradersservice.automation.GameSamples.neighbour
import com.anjo.spacetradersservice.automation.GameSamples.price
import com.anjo.spacetradersservice.automation.GameSamples.ship
import com.anjo.spacetradersservice.automation.GameSamples.waypoint
import com.anjo.spacetradersservice.generated.models.Agent
import com.anjo.spacetradersservice.generated.models.Cooldown
import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.generated.models.ShipModule
import com.anjo.spacetradersservice.generated.models.ShipMount
import com.anjo.spacetradersservice.generated.models.ShipRefineRequest.Produce
import com.anjo.spacetradersservice.generated.models.ShipRefineResponseData
import com.anjo.spacetradersservice.generated.models.ShipRefineResponseDataProducedInner
import com.anjo.spacetradersservice.generated.models.Siphon
import com.anjo.spacetradersservice.generated.models.SiphonShipResponseData
import com.anjo.spacetradersservice.generated.models.SiphonYield
import com.anjo.spacetradersservice.generated.models.TradeSymbol
import com.anjo.spacetradersservice.generated.models.WaypointTrait
import com.anjo.spacetradersservice.generated.models.WaypointTraitSymbol
import com.anjo.spacetradersservice.generated.models.WaypointType
import com.anjo.spacetradersservice.service.MarketPriceService
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

class AdvancedRoutinesTest {
    private val operations = mockk<ShipOperations>(relaxed = true)
    private val atlas = mockk<SystemAtlas>(relaxed = true)
    private val prices = mockk<MarketPriceService>()
    private val seller = CargoSeller(operations, atlas, prices)
    private val desk = ContractDesk(operations)
    private val siphoning = SiphonRoutine(operations, atlas, seller, desk)
    private val refining = RefiningRoutine(operations, seller, desk, MiningRoutine(operations, atlas, seller, desk), siphoning)
    private val jumping = JumpTradingRoutine(operations, atlas, prices, seller, TradingRoutine(operations, atlas, prices, seller))
    private val siphon = listOf(ShipMount.Symbol.MOUNT_GAS_SIPHON_I)
    private val refinery = listOf(ShipModule.Symbol.MODULE_ORE_REFINERY_I)

    @BeforeEach
    fun prepareSystems() {
        coEvery { atlas.map("X1-T") } returns crossing
        coEvery { atlas.map("X1-U") } returns neighbour
        coEvery { atlas.connections(GATE) } returns listOf(OTHER_GATE)
        coEvery { atlas.connections(OTHER_GATE) } returns listOf(GATE)
        coEvery { prices.inSystem(any()) } returns emptyList()
        coEvery { operations.contracts(TOKEN) } returns emptyList()
        coEvery { operations.ships(TOKEN) } returns emptyList()
        coEvery { operations.agent(TOKEN) } returns Agent("AGENT", IRON_MARKET, 100_000, "COSMIC", 1)
        coEvery { operations.travel(any(), any(), TOKEN) } answers { BotStep("travel ${secondArg<String>()}") }
    }

    @Test
    fun `should siphon at the gas giant when the hold has space`() =
        runTest {
            // given
            val yield = Siphon("SHIP-1", SiphonYield(TradeSymbol.HYDROCARBON, 7))
            coEvery { operations.siphon(any(), TOKEN) } returns
                SiphonShipResponseData(Cooldown("SHIP-1", 70, 70), yield, ship(cargo = mapOf("HYDROCARBON" to 7)).cargo, emptyList())

            // when
            val arrived = siphoning.step(ship(at = GAS_GIANT, mounts = siphon), TOKEN)

            // then
            arrived shouldBe BotStep("Siphoned 7 HYDROCARBON, cargo 7 of 40", 71.seconds)
            siphoning.step(ship(at = ORE_MARKET, mounts = siphon), TOKEN).status shouldBe "travel $GAS_GIANT"
            siphoning.step(ship(at = GAS_GIANT, mounts = siphon, cooldown = 9), TOKEN).wait shouldBe 10.seconds
            siphoning.step(ship(), TOKEN).status shouldContain "needs a gas siphon"
        }

    @Test
    fun `should refine a full batch when the ship carries it`() =
        runTest {
            // given
            val loaded = refiner(cargo = mapOf("IRON_ORE" to 100))
            val iron = ShipRefineResponseDataProducedInner("IRON", 10)
            coEvery { operations.refine(loaded, Produce.IRON, TOKEN) } returns
                ShipRefineResponseData(loaded.cargo, Cooldown("SHIP-1", 60, 60), listOf(iron), emptyList())

            // then
            refining.step(loaded, TOKEN) shouldBe BotStep("Refined 10 IRON from 100 IRON_ORE", 61.seconds)
        }

    @Test
    fun `should keep the ore of a contract when refining`() =
        runTest {
            // given
            coEvery { operations.contracts(TOKEN) } returns listOf(contract(good = "IRON_ORE"))

            // when
            refining.step(refiner(cargo = mapOf("IRON_ORE" to 160)), TOKEN)

            // then
            coVerify(exactly = 0) { operations.refine(any(), any(), TOKEN) }
        }

    @Test
    fun `should take ore from the mining ship when it is at the same place`() =
        runTest {
            // given
            val near = ship(cargo = mapOf("IRON_ORE" to 30, "QUARTZ_SAND" to 5), symbol = "SHIP-2")
            val far = ship(at = "X1-T-Z1", cargo = mapOf("COPPER_ORE" to 39), symbol = "SHIP-3")
            coEvery { operations.ships(TOKEN) } returns listOf(refiner(), near, far)

            // when
            val step = refining.step(refiner(cargo = mapOf("IRON_ORE" to 90)), TOKEN)

            // then
            step.status shouldBe "Took 10 IRON_ORE from SHIP-2"
            coVerify { operations.transfer(near, any(), "IRON_ORE", 10, TOKEN) }
            refining.step(refiner(at = ORE_MARKET), TOKEN).status shouldBe "travel X1-T-Z1"
        }

    @Test
    fun `should sell the metal when another batch does not fit`() =
        runTest {
            // when & then
            refining.step(refiner(at = ORE_MARKET, cargo = mapOf("IRON" to 70)), TOKEN).status shouldBe "travel $IRON_MARKET"
            refining.step(refiner(), TOKEN).status shouldStartWith "Waiting for goods to refine"
            refining.step(ship(), TOKEN).status shouldContain "needs a refinery"
        }

    @Test
    fun `should trade through the gate when the profit pays for the jump`() =
        runTest {
            // given
            coEvery { prices.inSystem("X1-T") } returns listOf(price(IRON_MARKET, "IRON", 100, 90), price(GATE, "ANTIMATTER", 5_000, 4_900))
            coEvery { prices.inSystem("X1-U") } returns listOf(price(OTHER_MARKET, "IRON", 1_100, 1_000))

            // when
            val bought = jumping.step(ship(at = IRON_MARKET), TOKEN)

            // then
            bought.status shouldContain "to sell at $OTHER_MARKET"
            jumping.step(ship(at = IRON_MARKET, cargo = mapOf("IRON" to 20)), TOKEN).status shouldBe "travel $GATE"
            jumping.step(ship(at = GATE, cargo = mapOf("IRON" to 20)), TOKEN).status shouldBe "Jumped to X1-U"
            coVerify { operations.jump(any(), OTHER_GATE, TOKEN) }
            jumping.step(ship(at = OTHER_GATE, cargo = mapOf("IRON" to 20)), TOKEN).status shouldBe "travel $OTHER_MARKET"
        }

    @Test
    fun `should sell in the same system when the jump costs more than it earns`() =
        runTest {
            // given
            coEvery { prices.inSystem("X1-T") } returns listOf(price(IRON_MARKET, "IRON", 100, 90))
            coEvery { prices.inSystem("X1-U") } returns listOf(price(OTHER_MARKET, "IRON", 220, 200))

            // then
            jumping.step(ship(at = ORE_MARKET, cargo = mapOf("IRON" to 20)), TOKEN).status shouldBe "travel $IRON_MARKET"
        }

    @Test
    fun `should sell in the same system when the credits do not cover the jump`() =
        runTest {
            // given
            coEvery { prices.inSystem("X1-T") } returns listOf(price(IRON_MARKET, "IRON", 100, 90))
            coEvery { prices.inSystem("X1-U") } returns listOf(price(OTHER_MARKET, "IRON", 6_000, 5_000))
            coEvery { operations.agent(TOKEN) } returns Agent("AGENT", IRON_MARKET, 10_000, "COSMIC", 1)

            // when & then
            jumping.step(ship(at = GATE, cargo = mapOf("IRON" to 20)), TOKEN).status shouldBe "travel $IRON_MARKET"
        }

    @Test
    fun `should explain why it waits when the gate is closed`() =
        runTest {
            // given
            val closed = waypoint(GATE, WaypointType.JUMP_GATE, 200, isUnderConstruction = true)
            coEvery { atlas.map("X1-T") } returns SystemMap(GameSamples.map.waypoints + closed, crossing.posts)

            // then
            jumping.step(ship(), TOKEN).status shouldBe "The jump gate at $GATE is under construction"
        }

    @Test
    fun `should jump to an unknown system when the prices at home are current`() =
        runTest {
            // given
            val home = listOf(ORE_MARKET, IRON_MARKET, FAR_MARKET).map { price(it, "IRON", 100, 90) }
            coEvery { prices.inSystem("X1-T") } returns home

            // then
            jumping.step(ship(at = GATE), TOKEN).status shouldBe "Jumped to X1-U"
            coEvery { operations.agent(TOKEN) } returns Agent("AGENT", IRON_MARKET, 10_000, "COSMIC", 1)
            jumping.step(ship(at = GATE), TOKEN).status shouldBe "Not enough credits for a jump"
        }

    @Test
    fun `should not jump to a system when it has nothing to trade or chart`() =
        runTest {
            // given
            coEvery { atlas.map("X1-U") } returns SystemMap(neighbour.waypoints, emptyList())
            coEvery { prices.inSystem("X1-T") } returns
                listOf(ORE_MARKET, FAR_MARKET, IRON_MARKET).map { price(it, "IRON", buy = 50, sell = 49) }

            // when
            val step = jumping.step(ship(at = GATE), TOKEN)

            // then
            step.status shouldBe "No profitable route, prices are current"
            coVerify(exactly = 0) { operations.jump(any(), any(), TOKEN) }
        }

    @Test
    fun `should chart the place when nobody described it`() =
        runTest {
            // given
            val trait = WaypointTrait(WaypointTraitSymbol.UNCHARTED, "Uncharted", "Uncharted")
            val planet = waypoint(OTHER_MARKET, WaypointType.PLANET, 20, listOf(trait))
            coEvery { atlas.map("X1-U") } returns SystemMap(listOf(neighbour.waypoints.first(), planet), emptyList())

            // then
            jumping.step(ship(at = OTHER_GATE), TOKEN).status shouldBe "travel $OTHER_MARKET"
            jumping.step(ship(at = OTHER_MARKET), TOKEN).status shouldBe "Charted $OTHER_MARKET"
            coVerifyOrder {
                operations.chart(any(), TOKEN)
                atlas.forget("X1-U")
            }
        }

    @Test
    fun `should stay in the system when a recorded price belongs to an uncharted place`() =
        runTest {
            // given
            coEvery { atlas.map("X1-U") } returns SystemMap(neighbour.waypoints, emptyList())
            coEvery { prices.inSystem("X1-T") } returns listOf(price(IRON_MARKET, "IRON", 100, 90), price(ORE_MARKET, "IRON", 500, 490))
            coEvery { prices.inSystem("X1-U") } returns listOf(price(OTHER_MARKET, "IRON", 6_000, 5_000))

            // then
            jumping.step(ship(at = IRON_MARKET), TOKEN).status shouldContain "to sell at $ORE_MARKET"
            jumping.step(ship(at = GATE, cargo = mapOf("IRON" to 20)), TOKEN).status shouldBe "travel $IRON_MARKET"
        }

    @Test
    fun `should explain why it does not trade when the ship or the gate does not allow it`() =
        runTest {
            // given
            val closedNeighbour = waypoint(OTHER_GATE, WaypointType.JUMP_GATE, 0, isUnderConstruction = true)

            // when & then
            jumping.step(ship(capacity = 0), TOKEN).status shouldBe "The ship has no cargo hold"
            coEvery { atlas.map("X1-U") } returns SystemMap(listOf(closedNeighbour), emptyList())
            jumping.step(ship(), TOKEN).status shouldBe "No open jump gate is connected to $GATE"
            coEvery { atlas.map("X1-T") } returns GameSamples.map
            jumping.step(ship(), TOKEN).status shouldBe "This system has no jump gate"
        }

    @Test
    fun `should wait at the gate when the jump drive cools down`() =
        runTest {
            // given
            coEvery { prices.inSystem("X1-U") } returns listOf(price(OTHER_MARKET, "IRON", 2_100, 2_000))

            // when
            val step = jumping.step(ship(at = GATE, cargo = mapOf("IRON" to 20), cooldown = 30), TOKEN)

            // then
            step shouldBe BotStep("Waiting for the cooldown", 31.seconds)
            coVerify(exactly = 0) { operations.jump(any(), any(), TOKEN) }
        }

    @Test
    fun `should wait when all prices in both systems are current`() =
        runTest {
            // given
            coEvery { prices.inSystem("X1-T") } returns
                listOf(ORE_MARKET, IRON_MARKET, FAR_MARKET).map { price(it, "IRON", 100, 90) }
            coEvery { prices.inSystem("X1-U") } returns listOf(price(OTHER_MARKET, "IRON", 100, 90))

            // when & then
            jumping.step(ship(at = GATE), TOKEN).status shouldBe "No profitable route, prices are current"
        }

    @Test
    fun `should go back through the gate when the best route starts in the other system`() =
        runTest {
            // given
            coEvery { prices.inSystem("X1-T") } returns listOf(price(IRON_MARKET, "IRON", 9_100, 9_000))
            coEvery { prices.inSystem("X1-U") } returns listOf(price(OTHER_MARKET, "IRON", 100, 90))

            // when & then
            jumping.step(ship(at = GATE), TOKEN).status shouldBe "Jumped to X1-U"
        }

    @Test
    fun `should refine fuel from gas when the ship carries a fuel refinery`() =
        runTest {
            // given
            val fuelRefinery = listOf(ShipModule.Symbol.MODULE_FUEL_REFINERY_I)
            val loaded = ship(cargo = mapOf("HYDROCARBON" to 100), capacity = 160, mounts = emptyList(), modules = fuelRefinery)
            val waiting =
                ship(cargo = mapOf("HYDROCARBON" to 100), capacity = 160, cooldown = 4, mounts = emptyList(), modules = fuelRefinery)
            coEvery { operations.refine(loaded, Produce.FUEL, TOKEN) } returns
                ShipRefineResponseData(
                    loaded.cargo,
                    Cooldown("SHIP-1", 60, 60),
                    listOf(ShipRefineResponseDataProducedInner("FUEL", 10)),
                    emptyList(),
                )

            // when & then
            refining.step(loaded, TOKEN).status shouldBe "Refined 10 FUEL from 100 HYDROCARBON"
            refining.step(waiting, TOKEN).status shouldBe "Waiting for the cooldown"
            val siphoner = ship(at = ORE_MARKET, capacity = 160, mounts = siphon, modules = fuelRefinery)
            refining.step(siphoner, TOKEN).status shouldBe "travel $GAS_GIANT"
        }

    @Test
    fun `should mine the ore itself when the refiner has a laser`() =
        runTest {
            // when & then
            refining.step(ship(at = ORE_MARKET, capacity = 160, modules = refinery), TOKEN).status shouldBe "travel $ASTEROID"
        }

    @Test
    fun `should explain why it does not siphon when the system or the hold does not allow it`() =
        runTest {
            // given
            coEvery { atlas.map("X1-T") } returns GameSamples.map

            // when & then
            siphoning.step(ship(at = ORE_MARKET, mounts = siphon), TOKEN).status shouldBe "This system has no gas giant"
            val full = ship(at = GAS_GIANT, cargo = mapOf("MODULE_CREW_QUARTERS_I" to 40), mounts = siphon)
            siphoning.step(full, TOKEN).status shouldBe "The hold is full of equipment"
        }

    private fun refiner(
        at: String = ASTEROID,
        cargo: Map<String, Int> = emptyMap(),
    ): Ship = ship(at = at, cargo = cargo, capacity = 160, mounts = emptyList(), modules = refinery)
}
