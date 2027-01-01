package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Agent
import com.anjo.spacetradersserver.model.Cargo
import com.anjo.spacetradersserver.model.Contract
import com.anjo.spacetradersserver.model.Extraction
import com.anjo.spacetradersserver.model.Market
import com.anjo.spacetradersserver.model.MarketTransaction
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.ServiceTransaction
import com.anjo.spacetradersserver.model.Ship
import com.anjo.spacetradersserver.model.TradeType
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeIn
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.time.Duration.Companion.days

private const val SHIP = "/my/ships/TESTER-1"

class EconomyTest {
    private suspend fun TestGame.credits() = get("/my/agent").read<Agent>().credits

    private suspend fun TestGame.market(symbol: String): Market = get("/systems/${symbol.systemOf()}/waypoints/$symbol/market").read()

    private suspend fun TestGame.exporter(good: String) =
        world.play {
            val home = agent("TESTER").agent.headquarters.systemOf()
            all(Kinds.market)
                .entries
                .first { (at, market) ->
                    at.startsWith("$home-") &&
                        market.goods.any { it.symbol == good && it.type == TradeType.EXPORT }
                }.key
        }

    @Test
    fun `should show prices only when a ship is at the market`() =
        playing {
            // given
            register()
            val symbol = exporter("IRON")
            place("TESTER-1", home().first { it.type == "ASTEROID" }.symbol)
            place("TESTER-2", home().first { it.type == "ASTEROID" }.symbol)

            // when & then
            market(symbol).tradeGoods shouldBe null
            place("TESTER-1", symbol)
            checkNotNull(market(symbol).tradeGoods).forEach { it.sellPrice shouldBeLessThan it.purchasePrice }
        }

    @Test
    fun `should move the price and return when the agent trades and waits`() =
        playing {
            // given
            register()
            val symbol = exporter("IRON")
            place("TESTER-1", symbol)
            clock.advance(30.days / 5)

            suspend fun price() = checkNotNull(market(symbol).tradeGoods).first { it.symbol == "IRON" }.purchasePrice
            val before = price()
            val credits = credits()

            // when
            val bought = post("$SHIP/purchase", "symbol" to "IRON", "units" to 40).read<MarketTransaction>("transaction")

            // then
            credits() shouldBe credits - bought.totalPrice
            val raised = price()
            raised shouldBeGreaterThan before
            post("$SHIP/sell", "symbol" to "IRON", "units" to 40).read<MarketTransaction>("transaction").totalPrice shouldBeLessThan
                bought.totalPrice
            price() shouldBeLessThan raised
            clock.advance(12.days / 24)
            abs(price() - before) shouldBeLessThan 3
        }

    @Test
    fun `should never earn credits when goods are sold and bought back`() =
        playing {
            // given
            register()
            val (symbol, good) =
                world.play {
                    all(Kinds.market).firstNotNullOf { (at, market) ->
                        market.goods.firstOrNull { it.type == TradeType.EXCHANGE && it.symbol.startsWith("MODULE") }?.let { at to it }
                    }
                }
            val volume = Catalog.tradeVolume(good.symbol, good.type)

            (0..100 step 10).forEach { supply ->
                place("TESTER-1", symbol)
                give("TESTER-1", good.symbol, volume)
                world.play {
                    val changed = good.copy(supply = supply.toDouble(), updatedAt = now)
                    put(Kinds.market, symbol, MarketRecord(listOf(changed)))
                }

                // when
                val sold = post("$SHIP/sell", "symbol" to good.symbol, "units" to volume).read<MarketTransaction>("transaction")
                val bought = post("$SHIP/purchase", "symbol" to good.symbol, "units" to volume).read<MarketTransaction>("transaction")

                // then
                withClue("${good.symbol} at supply $supply") { sold.totalPrice shouldBeLessThan bought.totalPrice }
            }
        }

    @Test
    fun `should keep the trades of the market when a full tank is refuelled`() =
        playing {
            // given
            register()
            val symbol = world.play { all(Kinds.market).entries.first { (_, market) -> market.goods.any { it.symbol == "FUEL" } }.key }
            place("TESTER-1", symbol)
            change("TESTER-1") { it.copy(fuel = it.fuel.copy(current = it.fuel.capacity)) }

            // when
            val refuelled = post("$SHIP/refuel")

            // then
            refuelled.status shouldBe 200
            market(symbol).transactions.orEmpty() shouldHaveSize 0
        }

    @Test
    fun `should refuse the trade when a rule is broken`() =
        playing {
            // given
            register()
            val symbol = exporter("IRON")
            post("$SHIP/orbit")

            // when & then
            post("$SHIP/purchase", "symbol" to "IRON", "units" to 1).errorCode shouldBe 4244
            place("TESTER-1", symbol)
            post("$SHIP/purchase", "symbol" to "IRON", "units" to 0).status shouldBe 422
            post("$SHIP/purchase", "symbol" to "IRON", "units" to -5).status shouldBe 422
            post("$SHIP/purchase", "symbol" to "IRON", "units" to 41).errorCode shouldBe 4217
            post("$SHIP/purchase", "symbol" to "ANTIMATTER", "units" to 1).errorCode shouldBe 4601
            post("$SHIP/sell", "symbol" to "IRON", "units" to 1).errorCode shouldBe 4218
            give("TESTER-1", "MERITIUM_ORE", 5)
            post("$SHIP/sell", "symbol" to "MERITIUM_ORE", "units" to 9).errorCode shouldBe 4219
            world.play { save(agent("TESTER").let { it.copy(agent = it.agent.copy(credits = 1)) }) }
            post("$SHIP/purchase", "symbol" to "IRON", "units" to 1).errorCode shouldBe 4600
            ship("TESTER-1").unitsOf("IRON") shouldBe 0
        }

    @Test
    fun `should earn money when a drone is bought and its ore is sold`() =
        playing {
            // given
            register()
            val yard =
                world.play {
                    all(Kinds.shipyard)
                        .entries
                        .first {
                            it.key.startsWith(agent("TESTER").agent.headquarters.systemOf()) &&
                                "SHIP_MINING_DRONE" in it.value.types
                        }.key
                }
            ship("TESTER-2").nav.waypointSymbol shouldBe yard

            // when
            val bought = post("/my/ships", "shipType" to "SHIP_MINING_DRONE", "waypointSymbol" to yard)

            // then
            bought.read<Agent>("agent").shipCount shouldBe 3
            val drone = bought.read<Ship>("ship").symbol
            place(drone, home().first { it.type == "ENGINEERED_ASTEROID" }.symbol, NavStatus.IN_ORBIT)
            val ore = post("/my/ships/$drone/extract").read<Extraction>("extraction").yield
            val buyer = world.play { all(Kinds.market).entries.first { (_, market) -> market.goods.any { it.symbol == ore.symbol } }.key }
            place(drone, buyer)
            val credits = credits()
            val sold = post("/my/ships/$drone/sell", "symbol" to ore.symbol, "units" to ore.units).read<MarketTransaction>("transaction")
            credits() shouldBe credits + sold.totalPrice
        }

    @Test
    fun `should pay the reward once when the contract is fulfilled`() =
        playing {
            // given
            register()
            val contract = get("/my/contracts").read<List<Contract>>().single()
            val path = "/my/contracts/${contract.id}"
            val delivery = contract.terms.deliver.single()
            val start = credits()

            // when & then
            post("$SHIP/negotiate/contract").errorCode shouldBe 4511
            post("$path/fulfill").errorCode shouldBe 4505
            post("$path/accept").status shouldBe 200
            post("$path/accept").errorCode shouldBe 4501
            post("$path/fulfill").errorCode shouldBe 4502

            suspend fun deliver(
                good: String,
                units: Int,
            ) = post("$path/deliver", "shipSymbol" to "TESTER-1", "tradeSymbol" to good, "units" to units)
            place("TESTER-1", home().first { it.type == "ASTEROID" }.symbol)
            deliver(delivery.tradeSymbol, 1).errorCode shouldBe 4510
            place("TESTER-1", delivery.destinationSymbol)
            deliver("DRUGS", 1).errorCode shouldBe 4508
            deliver(delivery.tradeSymbol, delivery.unitsRequired + 1).errorCode shouldBe 4509
            change("TESTER-1") { it.copy(cargo = Cargo(200)).load(delivery.tradeSymbol, delivery.unitsRequired) }
            deliver(delivery.tradeSymbol, delivery.unitsRequired).status shouldBe 200
            post("$path/fulfill").status shouldBe 200
            post("$path/fulfill").errorCode shouldBe 4504
            credits() shouldBe start + contract.terms.payment.onAccepted + contract.terms.payment.onFulfilled
            post("$SHIP/negotiate/contract").status shouldBe 201
        }

    @Test
    fun `should offer a contract that can be done at home when an agent negotiates`() {
        // when & then
        repeat(20) { seed ->
            playing(Settings(seed = seed.toLong(), accountToken = ACCOUNT, systems = 10)) {
                val contract = register().read<Contract>("contract")
                val delivery = contract.terms.deliver.single()
                val home = home()
                home.map { it.symbol }.contains(delivery.destinationSymbol) shouldBe true
                val minable = home.flatMap { place -> place.traits.flatMap { Catalog.deposits[it.symbol].orEmpty() } }
                val exported =
                    world.play {
                        home.mapNotNull { find(Kinds.market, it.symbol) }.flatMap { it.goods }.filter {
                            it.type ==
                                TradeType.EXPORT
                        }
                    }
                delivery.tradeSymbol shouldBeIn minable + exported.map { it.symbol }
            }
        }
    }

    @Test
    fun `should refuse the contract when the time is over`() =
        playing(Settings(seed = 7, accountToken = ACCOUNT, systems = 20, resetInterval = 60.days)) {
            // given
            val contract = register().read<Contract>("contract")
            clock.advance(2.days)

            // when & then
            post("/my/contracts/${contract.id}/accept").errorCode shouldBe 4503
            val next = post("$SHIP/negotiate/contract").read<Contract>("contract")
            post("/my/contracts/${next.id}/accept").status shouldBe 200
            clock.advance(8.days)
            post("/my/contracts/${next.id}/fulfill").errorCode shouldBe 4503
        }

    @Test
    fun `should change the ship when the shipyard works on it`() =
        playing {
            // given
            register()
            val yard = home().first { it.has("SHIPYARD") }.symbol
            place("TESTER-1", yard)
            give("TESTER-1", "MOUNT_MINING_LASER_I", 2)
            val start = credits()

            // when & then
            post("$SHIP/mounts/install", "symbol" to "MOUNT_MINING_LASER_I").status shouldBe 201
            post("$SHIP/mounts/install", "symbol" to "MOUNT_MINING_LASER_I").errorCode shouldBe 4251
            post("$SHIP/modules/remove", "symbol" to "MODULE_CARGO_HOLD_II").errorCode shouldBe 4217
            post("$SHIP/modules/install", "symbol" to "NOTHING").status shouldBe 422
            ship("TESTER-1").mounts shouldHaveSize 5
            credits() shouldBe start - 100
            change("TESTER-1") { it.copy(frame = it.frame.copy(condition = 0.2)) }
            val price = get("$SHIP/repair").read<ServiceTransaction>("transaction").totalPrice
            price shouldBeGreaterThan 0
            post("$SHIP/repair").read<Ship>("ship").frame.condition shouldBe 1.0
            credits() shouldBe start - 100 - price
            post("$SHIP/scrap").status shouldBe 200
            get(SHIP).status shouldBe 403
            withClue("ship count") { get("/my/agent").read<Agent>().shipCount shouldBe 1 }
        }
}
