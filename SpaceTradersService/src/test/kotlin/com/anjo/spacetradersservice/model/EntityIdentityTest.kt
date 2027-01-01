package com.anjo.spacetradersservice.model

import com.anjo.spacetradersservice.IntegrationTest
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

    private fun bot(ship: String) = ShipBot("identity", ship, BotTask.MINING, active = false, "", Instant.now())
}
