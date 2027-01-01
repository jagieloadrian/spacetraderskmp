package com.anjo.spacetraders

import androidx.compose.ui.test.ExperimentalTestApi
import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.api.CargoItem
import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.ShipCargo
import com.anjo.spacetraders.api.TradingPlace
import com.anjo.spacetraders.presentation.Command
import com.anjo.spacetraders.presentation.Dashboard
import com.anjo.spacetraders.presentation.NextStep
import com.anjo.spacetraders.presentation.isReadyToMine
import com.anjo.spacetraders.presentation.nextStep
import com.anjo.spacetraders.presentation.number
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class NextStepTest : StartedAppTest() {
    private val empty = Samples.emptyShip
    private val loaded = empty.copy(cargo = ShipCargo(80, 48, listOf(CargoItem("IRON_ORE", "Iron Ore", 48))))
    private val seller = Samples.places.last()

    private fun step(
        vararg ships: Ship,
        contract: Contract? = Samples.contract,
        bots: List<Bot> = emptyList(),
        places: List<TradingPlace>? = Samples.places,
    ) = nextStep(Dashboard(ships.toList(), bots, contract), "X1-UA6-A1", places)

    private fun Ship.at(waypoint: String) = copy(nav = nav.copy(waypointSymbol = waypoint))

    @Test
    fun `should lead through the contract when a ship is free`() {
        // given
        val done = Samples.delivery.copy(unitsFulfilled = Samples.delivery.unitsRequired)
        val delivered = Samples.contract.copy(terms = Samples.contract.terms.copy(deliver = listOf(done)))

        // when & then
        step(empty, contract = Samples.offeredContract) shouldBe NextStep.Accept(Samples.offeredContract)
        step(empty, places = null) shouldBe NextStep.Search(Samples.delivery)
        step(empty, places = emptyList()) shouldBe NextStep.NoSeller(Samples.delivery, empty)
        step(empty) shouldBe NextStep.FlyToSeller(Samples.delivery, empty, seller)
        step(empty.at(seller.waypointSymbol)) shouldBe NextStep.Buy(Samples.delivery, empty.at(seller.waypointSymbol))
        step(loaded.at("X1-UA6-A2")).shouldBeInstanceOf<NextStep.FlyToCustomer>().number shouldBe 3
        step(loaded) shouldBe NextStep.Deliver(Samples.contract, Samples.delivery, loaded)
        step(loaded, contract = delivered) shouldBe NextStep.Collect(delivered)
        step(empty, Samples.flyingShip) shouldBe NextStep.Wait(Samples.flyingShip)
        step(empty, Samples.flyingShip.copy(cargo = empty.cargo)) shouldBe NextStep.FlyToSeller(Samples.delivery, empty, seller)
        step(Samples.flyingShip) shouldBe NextStep.Wait(Samples.flyingShip)
    }

    @Test
    fun `should leave the contract to the ships of its system when another ship is free elsewhere`() {
        // given
        val distant = loaded.copy(symbol = "ORION-9", nav = loaded.nav.copy(systemSymbol = "X1-ZZ9", waypointSymbol = "X1-ZZ9-A1"))

        // when & then
        step(distant, empty) shouldBe NextStep.FlyToSeller(Samples.delivery, empty, seller)
        step(distant) shouldBe NextStep.StartBot(distant)
    }

    @Test
    fun `should buy only what fits and is still missing when the hold carries something`() {
        // given
        val delivery = Samples.delivery
        val cargo = ShipCargo(40, 30, listOf(CargoItem("IRON_ORE", "Iron ore", 10), CargoItem("ICE_WATER", "Ice water", 20)))

        // when & then
        NextStep.Buy(delivery, Samples.dockedShip.copy(cargo = cargo)).units shouldBe 10
        NextStep.Buy(delivery.copy(unitsFulfilled = 46), Samples.dockedShip.copy(cargo = cargo)).units shouldBe 4
    }

    @Test
    fun `should extract the goods when nobody sells them and the ship is at an asteroid`() {
        // given
        val miner = Samples.miningShip

        // when & then
        step(miner, places = emptyList()) shouldBe NextStep.Extract(Samples.delivery, miner)
        step(miner.copy(mounts = emptyList()), places = emptyList()).shouldBeInstanceOf<NextStep.NoSeller>()
    }

    @Test
    fun `should be ready to mine when the ship is at an asteroid and has free space`() {
        // given
        val miner = Samples.miningShip

        // when & then
        miner.isReadyToMine shouldBe true
        miner.copy(cargo = ShipCargo(80, 80, emptyList())).isReadyToMine shouldBe false
        miner.copy(mounts = emptyList()).isReadyToMine shouldBe false
        empty.isReadyToMine shouldBe false
    }

    @Test
    fun `should show the asteroids when nobody sells the goods`() {
        // given
        backend.on("GET /api/fleet", pageOf(empty)).on("GET /api/market/places/X1-UA6", emptyList<TradingPlace>())
        // when
        startedApp {
            click("Show asteroids")

            // then
            waitForText("Choose an asteroid and send a ship with a laser there.")
        }
    }

    @Test
    fun `should not send a full ship to a seller when it carries other goods`() {
        // given
        val full = empty.copy(cargo = ShipCargo(10, 10, listOf(CargoItem("IRON", "Iron", 10))))

        // when & then
        step(full) shouldBe NextStep.EmptyHold(full)
    }

    @Test
    fun `should respect the bots when they fly the ships`() {
        // given
        val mining = Samples.bots.first()
        val contracts = mining.copy(task = "CONTRACTS")

        // when & then
        step(empty, bots = listOf(contracts)) shouldBe NextStep.WatchBot(contracts)
        step(empty, bots = listOf(mining)) shouldBe NextStep.HandOver(empty)
        step(empty, bots = listOf(mining), contract = null) shouldBe NextStep.BuyShip
        step(empty, bots = listOf(mining.copy(active = false)), contract = null)
            .shouldBeInstanceOf<NextStep.FlyToHeadquarters>()
    }

    @Test
    fun `should ask for a contract when there is none`() {
        // given
        val home = empty.at("X1-UA6-A1")
        val probe = empty.copy(cargo = ShipCargo(0, 0, emptyList()))

        // when & then
        step(home, contract = null) shouldBe NextStep.AskForContract(home)
        step(probe, contract = null) shouldBe NextStep.StartBot(probe)
    }

    @Test
    fun `should list ships by urgency and tell where to sell when the state is known`() {
        // given
        val stopped = Samples.bots.first().copy(shipSymbol = "ORION-3", active = false)
        val dashboard = Dashboard(listOf(Samples.flyingShip, Samples.ship, Samples.distantShip), listOf(stopped), Samples.contract)

        // when
        val command = Command(Samples.agent, dashboard, Samples.places)

        // then
        command.fleet.map { it.ship.symbol } shouldBe listOf("ORION-3", "ORION-1", "ORION-2")
        command.goods.map { it.item.symbol to it.item.units } shouldBe listOf("IRON_ORE" to 180, "MOUNT_GAS_SIPHON_I" to 15)
        command.goods.map { it.isOrdered } shouldBe listOf(true, false)
        command.goods
            .last()
            .buyer
            ?.waypointSymbol shouldBe "X1-UA6-A2"
    }

    @Test
    fun `should send the ship to the seller from the home screen when goods are missing`() {
        // given
        backend
            .on("GET /api/fleet", pageOf(empty))
            .on("POST /api/fleet/ORION-1/orbit", "{}")
            .on("POST /api/fleet/ORION-1/navigate", "{}")
        // when
        startedApp {
            waitForText("Step 2 of 5: Get the goods")
            waitForText("Buy iron ore at X1-UA6-A2.")
            click("Send ORION-1")

            // then
            waitForText("ORION-1 is flying to X1-UA6-A2")
            sent("POST /api/fleet/ORION-1/navigate") shouldBe listOf("""{"waypointSymbol":"X1-UA6-A2"}""")
        }
    }

    @Test
    fun `should accept the contract from the home screen when it is offered`() {
        // given
        backend
            .on("GET /api/contracts", pageOf(Samples.offeredContract))
            .on("POST /api/contracts/contract-2/accept", Samples.contract)
        // when
        startedApp {
            click("Accept contract")

            // then
            waitForText("Contract accepted")
            sent("POST /api/contracts/contract-2/accept") shouldHaveSize 1
        }
    }

    @Test
    fun `should start the contract bot when the player hands the contract over`() {
        // given
        backend.on("GET /api/fleet", pageOf(empty)).on("PUT /api/automation/bots/ORION-1", "{}")
        // when
        startedApp {
            click("Let a bot do it")

            // then
            waitForText("Contracts bot started on ORION-1")
            sent("PUT /api/automation/bots/ORION-1") shouldBe listOf("""{"task":"CONTRACTS"}""")
        }
    }

    @Test
    fun `should not send the ship when the fuel is too low`() {
        // given
        backend.on("GET /api/fleet", pageOf(empty.copy(fuel = empty.fuel.copy(current = 5))))
        // when
        startedApp {
            waitForText("Not enough fuel: needs 62, has 5")
            click("Open the ship")

            // then
            waitForText("Flight mode")
        }
    }
}
