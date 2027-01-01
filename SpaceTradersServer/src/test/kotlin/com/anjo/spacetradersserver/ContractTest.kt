package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Cargo
import com.anjo.spacetradersserver.model.Contract
import com.anjo.spacetradersserver.model.Fuel
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.Survey
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class ContractTest {
    private suspend fun TestGame.succeed(
        path: String,
        vararg fields: Pair<String, Any>,
    ) = post(path, *fields).also { withClue("$path ${it.text}") { (it.status < 300) shouldBe true } }

    private suspend fun TestGame.read(path: String) = get(path).also { withClue("$path ${it.text}") { (it.status < 300) shouldBe true } }

    @Test
    fun `should match the specification when every operation is called`() =
        playing {
            // given
            val registered = register()
            val contract = registered.read<Contract>("contract")
            val waypoints = home()
            val system = waypoints.first().systemSymbol
            val yard = waypoints.first { it.has("SHIPYARD") }.symbol
            val gate = waypoints.first { it.type == "JUMP_GATE" }.symbol
            val asteroid = waypoints.first { it.type == "ENGINEERED_ASTEROID" }.symbol
            val command = "/my/ships/TESTER-1"
            world.play { earn("TESTER", 5_000_000) }

            // when & then
            listOf(
                "",
                "/systems",
                "/systems/$system",
                "/systems/$system/waypoints?traits=MARKETPLACE&limit=20",
                "/systems/$system/waypoints/$yard",
                "/systems/$system/waypoints/$yard/market",
                "/systems/$system/waypoints/$yard/shipyard",
                "/systems/$system/waypoints/$gate/jump-gate",
                "/systems/$system/waypoints/$gate/construction",
                "/factions",
                "/factions/COSMIC",
                "/agents",
                "/agents/TESTER",
                "/market/supply-chain",
                "/my/agent",
                "/my/contracts",
                "/my/contracts/${contract.id}",
                "/my/ships",
                command,
                "$command/cargo",
                "$command/nav",
                "$command/mounts",
                "$command/modules",
                "$command/cooldown",
            ).forEach { read(it.ifEmpty { "/" }) }

            val delivery = contract.terms.deliver.single()
            succeed("/my/contracts/${contract.id}/accept")
            place("TESTER-1", delivery.destinationSymbol)
            var missing = delivery.unitsRequired
            while (missing > 0) {
                val units = minOf(missing, 40)
                give("TESTER-1", delivery.tradeSymbol, units)
                succeed(
                    "/my/contracts/${contract.id}/deliver",
                    "shipSymbol" to "TESTER-1",
                    "tradeSymbol" to delivery.tradeSymbol,
                    "units" to units,
                )
                missing -= units
            }
            succeed("/my/contracts/${contract.id}/fulfill")
            succeed("$command/negotiate/contract")

            place("TESTER-1", yard)
            succeed("$command/purchase", "symbol" to "FUEL", "units" to 2)
            succeed("$command/jettison", "symbol" to "FUEL", "units" to 1)
            succeed("$command/sell", "symbol" to "FUEL", "units" to 1)
            succeed("/my/ships", "shipType" to "SHIP_LIGHT_SHUTTLE", "waypointSymbol" to yard)
            give("TESTER-1", "IRON", 5)
            succeed("$command/transfer", "shipSymbol" to "TESTER-3", "tradeSymbol" to "IRON", "units" to 5)
            read("/my/ships/TESTER-3/repair")
            succeed("/my/ships/TESTER-3/repair")
            read("/my/ships/TESTER-3/scrap")
            succeed("/my/ships/TESTER-3/scrap")
            succeed("$command/mounts/remove", "symbol" to "MOUNT_SURVEYOR_II")
            succeed("$command/mounts/install", "symbol" to "MOUNT_SURVEYOR_II")
            succeed("$command/modules/remove", "symbol" to "MODULE_CREW_QUARTERS_I")
            succeed("$command/modules/install", "symbol" to "MODULE_CREW_QUARTERS_I")

            succeed("$command/orbit")
            call("PATCH", "$command/nav", "flightMode" to "DRIFT").status shouldBe 200
            succeed("$command/navigate", "waypointSymbol" to asteroid)
            clock.advance(6.hours)
            val survey = succeed("$command/survey").read<List<Survey>>("surveys").first()
            clock.advance(5.minutes)
            call("POST", "$command/extract/survey", body = gameJson.encodeToString(survey)).status shouldBe 201
            read("$command/cooldown")
            clock.advance(1.hours)
            succeed("$command/extract")
            place("TESTER-1", waypoints.first { it.type == "GAS_GIANT" }.symbol, NavStatus.IN_ORBIT)
            succeed("$command/siphon")
            listOf("systems", "waypoints", "ships").forEach {
                clock.advance(1.hours)
                succeed("$command/scan/$it")
            }
            place("TESTER-1", asteroid, NavStatus.IN_ORBIT)
            succeed("$command/dock")
            succeed("$command/refuel")

            finishGate(gate, command)
            refineChartAndWarp(command)
            clock.advance(1.days)
            specification.unchecked.shouldBeEmpty()
        }

    private suspend fun TestGame.finishGate(
        gate: String,
        command: String,
    ) {
        val path = "/systems/${gate.systemOf()}/waypoints/$gate"
        place("TESTER-1", gate)
        world.play { construction(gate).materials.associate { it.tradeSymbol to it.required } }.forEach { (good, required) ->
            repeat(required / 20) {
                give("TESTER-1", good, 20)
                succeed("$path/construction/supply", "shipSymbol" to "TESTER-1", "tradeSymbol" to good, "units" to 20)
            }
        }
        val target =
            world.play {
                checkNotNull(find(Kinds.gate, gate)).connections.firstOrNull { !waypoint(it).isUnderConstruction }
            }
        succeed("$command/orbit")
        succeed("$command/jump", "waypointSymbol" to checkNotNull(target))
    }

    private suspend fun TestGame.refineChartAndWarp(command: String) {
        val uncharted = world.play { all(Kinds.waypoint).values.first { it.waypoint.chart == null }.waypoint }
        place("TESTER-1", uncharted.symbol, NavStatus.IN_ORBIT)
        change("TESTER-1") { ship ->
            val extra = listOf("MODULE_ORE_REFINERY_I", "MODULE_WARP_DRIVE_I", "MODULE_CARGO_HOLD_III").map { Catalog.modules.getValue(it) }
            ship.copy(modules = ship.modules + extra, cargo = Cargo(120), fuel = Fuel(9000, 9000)).load("IRON_ORE", 100)
        }
        succeed("$command/chart")
        succeed("$command/refine", "produce" to "IRON")
        val target = world.play { nearbySystems(ship("TESTER", "TESTER-1")).first().symbol }
        val destination = world.play { system(target).waypoints.first().symbol }
        succeed("$command/warp", "waypointSymbol" to destination)
    }
}
