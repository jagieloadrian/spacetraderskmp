package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Survey
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.serialization.Serializable

@Serializable
private data class ExtractRequest(
    val survey: Survey? = null,
)

@Serializable
private data class RefineRequest(
    val produce: String,
)

fun Route.miningRoutes(world: World) {
    fun extracted(result: Extracted) =
        fields(
            "cooldown" to json(result.ship.cooldown),
            "extraction" to json(result.extraction),
            "cargo" to json(result.ship.cargo),
            "modifiers" to json(result.modifiers),
            "events" to json(result.events),
        )

    route(SHIP) {
        post("/survey") {
            withShip(world, HttpStatusCode.Created) { ship ->
                survey(ship).let { (surveyor, surveys) -> fields("cooldown" to json(surveyor.cooldown), "surveys" to json(surveys)) }
            }
        }
        post("/extract") {
            val request = body<ExtractRequest>()
            withShip(world, HttpStatusCode.Created) { extracted(extract(it, request.survey)) }
        }
        post("/extract/survey") {
            val survey = body<Survey>()
            withShip(world, HttpStatusCode.Created) { extracted(extract(it, survey)) }
        }
        post("/siphon") {
            withShip(world, HttpStatusCode.Created) { ship ->
                siphon(ship).let {
                    fields(
                        "cooldown" to json(it.ship.cooldown),
                        "siphon" to json(it.extraction),
                        "cargo" to json(it.ship.cargo),
                        "events" to json(it.events),
                    )
                }
            }
        }
        post("/refine") {
            val request = body<RefineRequest>()
            withShip(world, HttpStatusCode.Created) { ship ->
                refine(ship, request.produce).let {
                    fields(
                        "cargo" to json(it.ship.cargo),
                        "cooldown" to json(it.ship.cooldown),
                        "produced" to json(listOf(it.produced)),
                        "consumed" to json(listOf(it.consumed)),
                    )
                }
            }
        }
    }
}
