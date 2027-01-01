package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Fuel
import com.anjo.spacetradersserver.model.Market
import com.anjo.spacetradersserver.model.Nav
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.Shipyard
import com.anjo.spacetradersserver.model.TradeType
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class OfficialPricesTest {
    private data class Offer(
        val symbol: String,
        val type: TradeType,
        val volume: Int,
        val purchase: Int,
        val sell: Int,
    )

    private val measured =
        listOf(
            Offer("FOOD", TradeType.IMPORT, 60, 4216, 2033),
            Offer("FUEL", TradeType.EXCHANGE, 180, 72, 68),
            Offer("SILICON_CRYSTALS", TradeType.EXCHANGE, 180, 37, 33),
            Offer("IRON", TradeType.EXPORT, 60, 94, 46),
            Offer("IRON", TradeType.IMPORT, 60, 300, 145),
            Offer("IRON_ORE", TradeType.IMPORT, 60, 124, 60),
            Offer("MACHINERY", TradeType.EXPORT, 20, 1839, 882),
            Offer("MACHINERY", TradeType.IMPORT, 20, 5888, 2876),
            Offer("SHIP_PARTS", TradeType.IMPORT, 6, 14326, 6813),
            Offer("ADVANCED_CIRCUITRY", TradeType.EXPORT, 20, 4351, 2084),
        )

    @Test
    fun `should price goods like the official server when the supply is balanced`() =
        playing {
            // given
            register()
            val here = ship("TESTER-2").nav.waypointSymbol

            // when & then
            assertSoftly {
                measured.forEach { offer ->
                    world.play {
                        val good = GoodState(offer.symbol, offer.type, 1.0, equilibrium(offer.type), now)
                        put(Kinds.market, here, MarketRecord(listOf(good)))
                    }
                    val shown = checkNotNull(get("/systems/${here.systemOf()}/waypoints/$here/market").read<Market>().tradeGoods).single()
                    withClue("$offer $shown") {
                        shown.tradeVolume shouldBe offer.volume
                        shown.purchasePrice.toDouble() shouldBe (offer.purchase.toDouble() plusOrMinus offer.purchase * 0.03 + 1)
                        shown.sellPrice.toDouble() shouldBe (offer.sell.toDouble() plusOrMinus offer.sell * 0.03 + 1)
                    }
                }
            }
        }

    @Test
    fun `should fly as long as on the official server when the distance is the same`() =
        playing {
            // given
            register()
            post("/my/ships/TESTER-1/orbit")
            val start = ship("TESTER-1").nav.waypointSymbol
            val target = home().first { it.type == "JUMP_GATE" }

            // when & then
            mapOf(31 to 37L, 41 to 43L, 80 to 71L, 107 to 89L, 121 to 99L, 173 to 135L).forEach { (distance, seconds) ->
                val origin = world.play { waypoint(start) }
                world.play { put(Kinds.waypoint, target.symbol, WaypointRecord(target.copy(x = origin.x + distance, y = origin.y))) }
                val route = post("/my/ships/TESTER-1/navigate", "waypointSymbol" to target.symbol).read<Nav>("nav").route
                (route.arrival - route.departureTime).inWholeSeconds shouldBe seconds
                place("TESTER-1", start, NavStatus.IN_ORBIT)
                change("TESTER-1") { it.copy(fuel = Fuel(400, 400)) }
            }
        }

    @Test
    fun `should price ships like the official server when an agent visits the shipyard`() =
        playing {
            // given
            register()
            val here = ship("TESTER-2").nav.waypointSymbol
            val official =
                mapOf(
                    "SHIP_PROBE" to 20012,
                    "SHIP_MINING_DRONE" to 42940,
                    "SHIP_SURVEYOR" to 30902,
                    "SHIP_SIPHON_DRONE" to 50778,
                    "SHIP_LIGHT_SHUTTLE" to 88539,
                    "SHIP_LIGHT_HAULER" to 294743,
                )
            world.play { put(Kinds.shipyard, here, ShipyardRecord(official.keys.toList())) }

            // when
            val ships = checkNotNull(get("/systems/${here.systemOf()}/waypoints/$here/shipyard").read<Shipyard>().ships)

            // then
            assertSoftly {
                ships.forEach { it.purchasePrice.toDouble() shouldBe (official.getValue(it.type).toDouble() plusOrMinus 100.0) }
            }
        }
}
