package com.anjo.spacetradersservice.model

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.automation.GameSamples
import com.anjo.spacetradersservice.repository.MarketPriceRepository
import com.anjo.spacetradersservice.repository.ShipBotRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.OptimisticLockingFailureException
import java.time.Instant

class EntityIdentityTest : IntegrationTest() {
    @Autowired
    private lateinit var bots: ShipBotRepository

    @Autowired
    private lateinit var prices: MarketPriceRepository

    @Test
    fun `should compare entities by their id when they were read twice`() {
        // given
        bots.save(bot("SHIP-A"))

        // when
        val first = bots.findByOwnerSubAndShipSymbol("identity", "SHIP-A")
        val second = bots.findByOwnerSubAndShipSymbol("identity", "SHIP-A")

        // then
        first shouldBe second
        first.hashCode() shouldBe second.hashCode()
        bot("SHIP-A") shouldNotBe bot("SHIP-A")
    }

    @Test
    fun `should refuse the older copy when the row changed in the meantime`() {
        // given
        bots.save(bot("SHIP-B"))
        val old = checkNotNull(bots.findByOwnerSubAndShipSymbol("identity", "SHIP-B"))
        bots.save(checkNotNull(bots.findByOwnerSubAndShipSymbol("identity", "SHIP-B")).apply { status = "new" })

        // when & then
        shouldThrow<OptimisticLockingFailureException> { bots.save(old.apply { status = "old" }) }
    }

    @Test
    fun `should tell rows apart when their ids differ`() {
        // given
        val offer = GameSamples.offer("IRON", 10, 9)
        val price = prices.save(MarketPrice("X9-T", "X9-T-A1", "IRON", offer, Instant.now()))
        val other = prices.save(MarketPrice("X9-T", "X9-T-A2", "IRON", offer, Instant.now()))
        val agent = RegisteredAgent("identity", "NAME", "token", Instant.now())
        val registration = AutomaticRegistration("identity", "NAME", "COSMIC")

        // when & then
        prices.findByWaypointSymbol("X9-T-A1").single() shouldBe price
        price shouldNotBe other
        price shouldNotBe agent
        agent shouldBe agent
        agent shouldNotBe RegisteredAgent("identity", "NAME", "token", Instant.now())
        registration shouldBe AutomaticRegistration("identity", "OTHER", "COSMIC")
        registration shouldNotBe AutomaticRegistration("someone", "NAME", "COSMIC")
    }

    private fun bot(ship: String) = ShipBot("identity", ship, BotTask.MINING, active = false, "", Instant.now())
}
