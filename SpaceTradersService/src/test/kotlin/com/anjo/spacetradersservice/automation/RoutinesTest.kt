package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.automation.GameSamples.contract
import com.anjo.spacetradersservice.automation.GameSamples.map
import com.anjo.spacetradersservice.automation.GameSamples.market
import com.anjo.spacetradersservice.automation.GameSamples.offer
import com.anjo.spacetradersservice.automation.GameSamples.price
import com.anjo.spacetradersservice.automation.GameSamples.ship
import com.anjo.spacetradersservice.generated.models.Agent
import com.anjo.spacetradersservice.generated.models.Cooldown
import com.anjo.spacetradersservice.generated.models.ExtractShipResponseData
import com.anjo.spacetradersservice.generated.models.Extraction
import com.anjo.spacetradersservice.generated.models.ExtractionYield
import com.anjo.spacetradersservice.generated.models.ShipMount
import com.anjo.spacetradersservice.generated.models.Survey
import com.anjo.spacetradersservice.generated.models.SurveyDeposit
import com.anjo.spacetradersservice.generated.models.SurveyShipResponseData
import com.anjo.spacetradersservice.generated.models.TradeSymbol
import com.anjo.spacetradersservice.service.MarketPriceService
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.web.reactive.function.client.WebClientResponseException
import java.time.Instant
import java.time.OffsetDateTime
import kotlin.time.Duration.Companion.seconds

class RoutinesTest {
    private val operations = mockk<ShipOperations>(relaxed = true)
    private val atlas = mockk<SystemAtlas>()
    private val prices = mockk<MarketPriceService>()
    private val seller = CargoSeller(operations, atlas, prices)
    private val desk = ContractDesk(operations)
    private val mining = MiningRoutine(operations, atlas, seller, desk)
    private val contracts = ContractRoutine(operations, atlas, prices, seller, desk, mining)
    private val trading = TradingRoutine(operations, atlas, prices, seller)

    @BeforeEach
    fun prepareSystem() {
        coEvery { atlas.map("X1-T") } returns map
        coEvery { prices.inSystem("X1-T") } returns emptyList()
        coEvery { operations.contracts(TOKEN) } returns emptyList()
        coEvery { operations.agent(TOKEN) } returns Agent("AGENT", IRON_MARKET, 10_000, "COSMIC", 1)
        coEvery { operations.travel(any(), any(), TOKEN) } answers { BotStep("travel ${secondArg<String>()}") }
    }

    @Test
    fun `should fly to the engineered asteroid when the hold is empty`() =
        runTest {
            // when & then
            mining.step(ship(at = ORE_MARKET), TOKEN).status shouldBe "travel $ASTEROID"
        }

    @Test
    fun `should wait when the ship is on cooldown`() =
        runTest {
            // when & then
            mining.step(ship(cooldown = 40), TOKEN).wait shouldBe 41.seconds
            coVerify(exactly = 0) { operations.extract(any(), TOKEN) }
        }

    @Test
    fun `should extract from the survey with the contract good when surveys are available`() =
        runTest {
            // given
            val miner = ship(mounts = listOf(ShipMount.Symbol.MOUNT_MINING_LASER_I, ShipMount.Symbol.MOUNT_SURVEYOR_I))
            val useful = survey("useful", "IRON_ORE")
            coEvery { operations.contracts(TOKEN) } returns listOf(contract())
            coEvery { operations.survey(miner, TOKEN) } returns
                SurveyShipResponseData(Cooldown("SHIP-1", 60, 60), listOf(survey("other", "QUARTZ_SAND"), useful))
            coEvery { operations.extract(miner, useful, TOKEN) } returns extracted()

            // when
            val surveyed = mining.step(miner, TOKEN)
            val mined = mining.step(miner, TOKEN)

            // then
            surveyed.wait shouldBe 61.seconds
            mined.status shouldContain "Extracted 5 IRON_ORE"
            coVerify(exactly = 1) { operations.survey(miner, TOKEN) }
        }

    @Test
    fun `should keep the other surveys when one of them is refused`() =
        runTest {
            // given
            val miner = ship(mounts = listOf(ShipMount.Symbol.MOUNT_MINING_LASER_I, ShipMount.Symbol.MOUNT_SURVEYOR_I))
            val (used, other) = listOf(survey("used", "IRON_ORE"), survey("other", "IRON_ORE"))
            coEvery { operations.survey(miner, TOKEN) } returns SurveyShipResponseData(Cooldown("SHIP-1", 60, 60), listOf(used, other))
            coEvery { operations.extract(miner, used, TOKEN) } throws
                WebClientResponseException.create(409, "Conflict", HttpHeaders(), ByteArray(0), null)
            mining.step(miner, TOKEN)
            shouldThrow<WebClientResponseException> { mining.step(miner, TOKEN) }

            // when
            mining.step(miner, TOKEN)

            // then
            coVerify(exactly = 1) { operations.extract(miner, other, TOKEN) }
        }

    @Test
    fun `should name the full hold when equipment leaves no space for the contract`() =
        runTest {
            // given
            coEvery { operations.contracts(TOKEN) } returns listOf(contract(good = "IRON"))
            coEvery { operations.market(IRON_MARKET, TOKEN) } returns market(IRON_MARKET, offers = listOf(offer("IRON", 50, 49)))

            // when
            val step = contracts.step(ship(at = IRON_MARKET, cargo = mapOf("MODULE_CARGO_HOLD_I" to 40)), TOKEN)

            // then
            step.status shouldBe "The hold is full of equipment"
        }

    @Test
    fun `should deliver to the contract before selling when the hold is full`() =
        runTest {
            // given
            coEvery { operations.contracts(TOKEN) } returns listOf(contract(required = 30, fulfilledUnits = 10))
            val full = ship(at = ORE_MARKET, cargo = mapOf("IRON_ORE" to 40))
            val delivered = contract(required = 30, fulfilledUnits = 30)
            coEvery { operations.deliver(any(), full, "IRON_ORE", 20, TOKEN) } returns delivered

            // when
            val step = mining.step(full, TOKEN)

            // then
            step.status shouldBe "Contract fulfilled for 10000 credits"
            coVerify { operations.fulfill(delivered, TOKEN) }
            coVerify(exactly = 0) { operations.sell(any(), any(), any(), TOKEN) }
        }

    @Test
    fun `should sell in batches of the trade volume when the market is reached`() =
        runTest {
            // given
            val loaded = ship(at = ORE_MARKET, cargo = mapOf("IRON_ORE" to 35))
            coEvery { operations.market(ORE_MARKET, TOKEN) } returns market(ORE_MARKET, offers = listOf(offer("IRON_ORE", 62, 58)))
            coEvery { operations.sell(loaded, "IRON_ORE", any(), TOKEN) } answers { thirdArg<Int>() * 58 }

            // when
            val step = mining.step(loaded, TOKEN)

            // then
            step.status shouldBe "Sold cargo at $ORE_MARKET for 2030 credits"
            coVerifyOrder {
                operations.dock(loaded, TOKEN)
                operations.sell(loaded, "IRON_ORE", 20, TOKEN)
                operations.sell(loaded, "IRON_ORE", 15, TOKEN)
            }
        }

    @Test
    fun `should choose the market with the best known price when several buy the good`() =
        runTest {
            // given
            val full = ship(cargo = mapOf("IRON_ORE" to 40))
            mining.step(full, TOKEN).status shouldBe "travel $ORE_MARKET"

            // when
            coEvery { prices.inSystem("X1-T") } returns
                listOf(price(ORE_MARKET, "IRON_ORE", 62, 58), price(FAR_MARKET, "IRON_ORE", 90, 80))

            // then
            mining.step(full, TOKEN).status shouldBe "travel $FAR_MARKET"
        }

    @Test
    fun `should drop only extracted goods when no market buys them`() =
        runTest {
            // given
            val sand = ship(cargo = mapOf("QUARTZ_SAND" to 40))
            val food = ship(at = ORE_MARKET, cargo = mapOf("FOOD" to 40))

            // when
            mining.step(sand, TOKEN)
            val step = mining.step(food, TOKEN)

            // then
            coVerify { operations.jettison(sand, "QUARTZ_SAND", 40, TOKEN) }
            step.status shouldBe "No market in this system buys FOOD"
            coVerify(exactly = 0) { operations.jettison(food, any(), any(), TOKEN) }
        }

    @Test
    fun `should accept an offered contract when none is active`() =
        runTest {
            // given
            val offered = contract(accepted = false)
            coEvery { operations.contracts(TOKEN) } returns listOf(offered)

            // when
            contracts.step(ship(), TOKEN)

            // then
            coVerify { operations.accept(offered, TOKEN) }
        }

    @Test
    fun `should negotiate at the headquarters when no contract is left`() =
        runTest {
            // when & then
            contracts.step(ship(), TOKEN).status shouldBe "travel $IRON_MARKET"
            contracts.step(ship(at = IRON_MARKET), TOKEN)
            coVerify { operations.negotiate(any(), TOKEN) }
        }

    @Test
    fun `should buy only the missing units when a market sells the contract good`() =
        runTest {
            // given
            coEvery { operations.contracts(TOKEN) } returns listOf(contract(good = "IRON", required = 12))
            coEvery { operations.market(IRON_MARKET, TOKEN) } returns market(IRON_MARKET, offers = listOf(offer("IRON", 200, 190)))
            val buyer = ship(at = IRON_MARKET, cargo = mapOf("IRON" to 2))

            // when
            contracts.step(buyer, TOKEN)

            // then
            coVerify { operations.buy(buyer, "IRON", 10, TOKEN) }
        }

    @Test
    fun `should not buy when the good costs more than the contract pays`() =
        runTest {
            // given
            coEvery { operations.contracts(TOKEN) } returns listOf(contract(good = "IRON", required = 12, payment = 500))
            coEvery { operations.market(IRON_MARKET, TOKEN) } returns market(IRON_MARKET, offers = listOf(offer("IRON", 200, 190)))

            // when
            val step = contracts.step(ship(at = IRON_MARKET), TOKEN)

            // then
            step.status shouldContain "costs more than the contract pays"
            coVerify(exactly = 0) { operations.buy(any(), any(), any(), TOKEN) }
        }

    @Test
    fun `should mine when no market sells the contract ore`() =
        runTest {
            // given
            coEvery { operations.contracts(TOKEN) } returns listOf(contract())
            coEvery { operations.extract(any(), TOKEN) } returns extracted()

            // when
            val step = contracts.step(ship(cargo = mapOf("QUARTZ_SAND" to 5)), TOKEN)

            // then
            step.status shouldContain "Extracted"
        }

    @Test
    fun `should buy the most profitable good when prices are known`() =
        runTest {
            // given
            val known = listOf(price(IRON_MARKET, "IRON", 100, 90), price(ORE_MARKET, "IRON", 160, 150))
            coEvery { prices.inSystem("X1-T") } returns known
            val trader = ship(at = IRON_MARKET)

            // when
            val step = trading.step(trader, TOKEN)

            // then
            coVerify { operations.buy(trader, "IRON", 20, TOKEN) }
            step.status shouldContain "to sell at $ORE_MARKET"
            trading.step(ship(at = ORE_MARKET), TOKEN).status shouldBe "travel $IRON_MARKET"
        }

    @Test
    fun `should visit the market without prices when no route is profitable`() =
        runTest {
            // given
            coEvery { prices.inSystem("X1-T") } returns
                listOf(price(ORE_MARKET, "IRON", 100, 90), price(IRON_MARKET, "IRON", 100, 90, observedAt = Instant.now().minusSeconds(60)))

            // then
            trading.step(ship(at = ORE_MARKET, capacity = 0), TOKEN).status shouldBe "travel $FAR_MARKET"
        }

    @Test
    fun `should wait when all prices are current and nothing is profitable`() =
        runTest {
            // given
            coEvery { prices.inSystem("X1-T") } returns
                listOf(ORE_MARKET, IRON_MARKET, FAR_MARKET).map { price(it, "IRON", 100, 90) }

            // then
            trading.step(ship(at = ORE_MARKET), TOKEN).status shouldContain "prices are current"
        }

    @Test
    fun `should weigh the profit against the distance when routes compete`() {
        // given
        val known =
            listOf(
                price(ORE_MARKET, "IRON", 100, 90),
                price(IRON_MARKET, "IRON", 150, 140),
                price(ORE_MARKET, "FOOD", 100, 90),
                price(ASTEROID, "FOOD", 135, 130),
            )

        // then
        bestRoute(known, map, ORE_MARKET, capacity = 40, budget = 100_000)?.good shouldBe "FOOD"
        bestRoute(known, map, ORE_MARKET, capacity = 40, budget = 350)?.units shouldBe 3
        bestRoute(known, map, ORE_MARKET, capacity = 0, budget = 100_000) shouldBe null
    }

    @Test
    fun `should keep mining when the recorded price is higher than the contract pays`() =
        runTest {
            // given
            coEvery { atlas.map("X1-T") } returns SystemMap(map.waypoints, map.posts + sellerOf("COPPER_ORE"))
            coEvery { operations.contracts(TOKEN) } returns listOf(contract(good = "COPPER_ORE", required = 30, payment = 500))
            coEvery { prices.inSystem("X1-T") } returns listOf(price(IRON_MARKET, "COPPER_ORE", 200, 190))
            coEvery { operations.extract(any(), TOKEN) } returns extracted()

            // when
            val step = contracts.step(ship(), TOKEN)

            // then
            step.status shouldContain "Extracted"
        }

    @Test
    fun `should sell the rest when one good has no buyer`() =
        runTest {
            // given
            val mixed = ship(at = ORE_MARKET, cargo = mapOf("FOOD" to 5, "IRON_ORE" to 35))
            coEvery { operations.market(ORE_MARKET, TOKEN) } returns market(ORE_MARKET, offers = listOf(offer("IRON_ORE", 62, 58)))

            // when
            mining.step(mixed, TOKEN)

            // then
            coVerify { operations.sell(mixed, "IRON_ORE", 20, TOKEN) }
        }

    @Test
    fun `should go on mining when the unsellable good leaves space`() =
        runTest {
            // when & then
            mining.step(ship(at = ORE_MARKET, cargo = mapOf("FOOD" to 5)), TOKEN).status shouldBe "travel $ASTEROID"
        }

    @Test
    fun `should drop siphoned gas when no market buys it`() =
        runTest {
            // given
            val gas = ship(at = ORE_MARKET, cargo = mapOf("LIQUID_HYDROGEN" to 5))

            // when
            mining.step(gas, TOKEN)

            // then
            coVerify { operations.jettison(gas, "LIQUID_HYDROGEN", 5, TOKEN) }
        }

    @Test
    fun `should skip the route when the fuel costs more than it earns`() {
        // given
        val known = listOf(price(ORE_MARKET, "IRON", 100, 90), price(IRON_MARKET, "IRON", 110, 101))

        // then
        bestRoute(known, map, ORE_MARKET, capacity = 40, budget = 100_000) shouldBe null
    }

    @Test
    fun `should leave equipment out of the routes when it promises a profit`() {
        // given
        val known = listOf(price(ORE_MARKET, "MOUNT_SURVEYOR_I", 100, 90), price(IRON_MARKET, "MOUNT_SURVEYOR_I", 9_000, 8_000))

        // then
        bestRoute(known, map, ORE_MARKET, capacity = 40, budget = 100_000) shouldBe null
    }

    @Test
    fun `should wait before buying when the contract belongs to another system`() =
        runTest {
            // given
            coEvery { operations.contracts(TOKEN) } returns listOf(contract(good = "IRON", destination = OTHER_MARKET))

            // when
            val step = contracts.step(ship(at = IRON_MARKET), TOKEN)

            // then
            step.status shouldBe "The contract needs a ship in the system X1-U"
            coVerify(exactly = 0) { operations.buy(any(), any(), any(), TOKEN) }
        }

    @Test
    fun `should sell the ore when its contract belongs to another system`() =
        runTest {
            // given
            coEvery { operations.contracts(TOKEN) } returns listOf(contract(destination = OTHER_MARKET))

            // when & then
            mining.step(ship(cargo = mapOf("IRON_ORE" to 40)), TOKEN).status shouldBe "travel $ORE_MARKET"
        }

    private fun sellerOf(good: String): TradingPost {
        val waypoint = map.waypoints.first { it.symbol == IRON_MARKET }
        return TradingPost(waypoint, market(IRON_MARKET, exports = listOf(good)))
    }

    private fun survey(
        signature: String,
        good: String,
    ) = Survey(signature, ASTEROID, listOf(SurveyDeposit(good)), OffsetDateTime.now().plusMinutes(10), Survey.PropertySize.LARGE)

    private fun extracted() =
        ExtractShipResponseData(
            Cooldown("SHIP-1", 70, 70),
            Extraction("SHIP-1", ExtractionYield(TradeSymbol.IRON_ORE, 5)),
            ship(cargo = mapOf("IRON_ORE" to 5)).cargo,
            emptyList(),
        )
}
