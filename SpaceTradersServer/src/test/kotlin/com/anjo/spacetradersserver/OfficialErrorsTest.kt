package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Agent
import com.anjo.spacetradersserver.model.Construction
import com.anjo.spacetradersserver.model.Contract
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class OfficialErrorsTest {
    private data class Case(
        val method: String,
        val path: String,
        val status: Int,
        val code: Int,
        val fields: Map<String, Any> = emptyMap(),
        val bearer: String? = "agent",
    )

    @Test
    fun `should answer like the official server when a request is refused`() =
        playing {
            // given
            val contract = register().read<Contract>("contract")
            val agentToken = checkNotNull(token)
            val waypoints = home()
            val hq = get("/my/agent").read<Agent>().headquarters
            val system = hq.systemOf()
            val rock = waypoints.first { it.type == "ASTEROID" }.symbol
            val gate = waypoints.first { it.type == "JUMP_GATE" }.symbol
            val farYard =
                waypoints
                    .first {
                        it.has(
                            "SHIPYARD",
                        ) && it.symbol != ship("TESTER-2").nav.waypointSymbol && it.symbol != hq
                    }.symbol
            val ship = "/my/ships/TESTER-1"
            val probe = "/my/ships/TESTER-2"
            val docked =
                listOf(
                    Case("GET", "/my/agent", 401, 4103, bearer = null),
                    Case("GET", "/my/agent", 401, 4100, bearer = "abc"),
                    Case("GET", "/systems", 401, 4100, bearer = "abc"),
                    Case("POST", "/register", 401, 4103, mapOf("symbol" to "OTHER", "faction" to "COSMIC"), bearer = null),
                    Case("POST", "/register", 401, 4105, mapOf("symbol" to "OTHER", "faction" to "COSMIC")),
                    Case("POST", "/register", 422, 3001, mapOf("symbol" to "AB", "faction" to "COSMIC"), bearer = ACCOUNT),
                    Case("POST", "/register", 422, 3001, mapOf("symbol" to "OTHER", "faction" to "NOPE"), bearer = ACCOUNT),
                    Case("GET", "/systems/$system/waypoints/$rock/market", 404, 404),
                    Case("GET", "/systems/$system/waypoints/$rock/shipyard", 404, 404),
                    Case("GET", "/systems?limit=21", 422, 3001),
                    Case("GET", "/systems/$system/waypoints?traits=NOPE", 422, 3001),
                    Case("GET", "/systems/$system/waypoints?type=NOPE", 422, 3001),
                    Case("GET", "/my/ships/NOPE-1", 403, 403),
                    Case("POST", "$ship/navigate", 422, 3001),
                    Case("POST", "$ship/navigate", 400, 4236, mapOf("waypointSymbol" to rock)),
                    Case("POST", "$ship/survey", 400, 4223),
                    Case("POST", "$ship/sell", 422, 3001, mapOf("symbol" to "NOPE", "units" to 1)),
                    Case("POST", "$ship/sell", 422, 3001, mapOf("symbol" to "FOOD", "units" to 0)),
                    Case("POST", "$ship/refuel", 422, 3001, mapOf("units" to -1)),
                    Case("POST", "$ship/transfer", 422, 3001, mapOf("shipSymbol" to "TESTER-2", "tradeSymbol" to "FOOD", "units" to 0)),
                    Case("POST", "$ship/transfer", 400, 4233, mapOf("shipSymbol" to "TESTER-1", "tradeSymbol" to "FOOD", "units" to 1)),
                    Case("POST", "$ship/transfer", 400, 4231, mapOf("shipSymbol" to "NOPE-9", "tradeSymbol" to "FOOD", "units" to 1)),
                    Case("POST", "$ship/transfer", 400, 4234, mapOf("shipSymbol" to "TESTER-2", "tradeSymbol" to "FOOD", "units" to 1)),
                    Case("POST", "$ship/refine", 422, 3001, mapOf("produce" to "FOOD")),
                    Case("POST", "$ship/refine", 400, 4239, mapOf("produce" to "IRON")),
                    Case("POST", "$ship/mounts/remove", 400, 4246, mapOf("symbol" to "MOUNT_SURVEYOR_II")),
                    Case("POST", "$ship/modules/remove", 400, 4266, mapOf("symbol" to "MODULE_CREW_QUARTERS_I")),
                    Case("GET", "$ship/scrap", 400, 4263),
                    Case("GET", "$ship/repair", 400, 4264),
                    Case("POST", "/my/contracts/${contract.id}/fulfill", 400, 4505),
                    Case("POST", "/my/ships", 400, 4245, mapOf("shipType" to "SHIP_PROBE", "waypointSymbol" to farYard)),
                    Case(
                        "POST",
                        "/my/ships",
                        400,
                        4605,
                        mapOf(
                            "shipType" to "SHIP_BULK_FREIGHTER",
                            "waypointSymbol" to ship("TESTER-2").nav.waypointSymbol,
                        ),
                    ),
                    Case(
                        "POST",
                        "/systems/$system/waypoints/$gate/construction/supply",
                        400,
                        4218,
                        mapOf("shipSymbol" to "TESTER-1", "tradeSymbol" to "FAB_MATS", "units" to 1),
                    ),
                    Case("POST", "$probe/mounts/remove", 400, 4247, mapOf("symbol" to "MOUNT_SURVEYOR_II")),
                )
            val inOrbit =
                listOf(
                    Case("POST", "$ship/navigate", 400, 4201, mapOf("waypointSymbol" to "$system-ZZ99")),
                    Case("POST", "$ship/survey", 400, 4222),
                    Case("POST", "$ship/siphon", 400, 4259),
                    Case("POST", "$ship/jump", 400, 4254, mapOf("waypointSymbol" to gate)),
                    Case("POST", "$ship/warp", 400, 4241, mapOf("waypointSymbol" to gate)),
                )

            suspend fun verify(case: Case) {
                val bearer = if (case.bearer == "agent") agentToken else case.bearer
                val fields = case.fields.map { it.key to it.value }.toTypedArray()
                val reply = call(case.method, case.path, *fields, bearer = bearer)
                withClue("${case.method} ${case.path} ${reply.text}") {
                    (reply.status to reply.errorCode) shouldBe
                        (case.status to case.code)
                }
            }

            // then
            assertSoftly {
                docked.forEach { verify(it) }
                post("$ship/orbit").status shouldBe 200
                inOrbit.forEach { verify(it) }
                get("/systems/$system/waypoints/$hq/construction").read<Construction>() shouldBe Construction(hq, emptyList(), true)
                post("$ship/jettison", "symbol" to "FOOD", "units" to 1).status shouldBe 200
            }
        }
}
