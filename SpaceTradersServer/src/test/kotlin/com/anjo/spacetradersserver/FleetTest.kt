package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Agent
import com.anjo.spacetradersserver.model.Cargo
import com.anjo.spacetradersserver.model.ConditionEvent
import com.anjo.spacetradersserver.model.Cooldown
import com.anjo.spacetradersserver.model.Extraction
import com.anjo.spacetradersserver.model.Fuel
import com.anjo.spacetradersserver.model.MarketTransaction
import com.anjo.spacetradersserver.model.Nav
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.Route
import com.anjo.spacetradersserver.model.ScannedShip
import com.anjo.spacetradersserver.model.Survey
import com.anjo.spacetradersserver.model.Symbol
import com.anjo.spacetradersserver.model.Trait
import com.anjo.spacetradersserver.model.Waypoint
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val SHIP = "/my/ships/TESTER-1"

class FleetTest {
    private suspend fun TestGame.asteroid() = home().first { it.type == "ENGINEERED_ASTEROID" }.symbol

    @Test
    fun `should name equipment without its category when the ship is read`() =
        playing {
            // given
            register()

            // when & then
            ship("TESTER-1").mounts.map { it.name } shouldContain "Mining laser II"
            ship("TESTER-1").modules.map { it.name } shouldContain "Cargo hold II"
        }

    @Test
    fun `should arrive when the travel time passes`() =
        playing {
            // given
            register()
            post("$SHIP/orbit")
            val target = asteroid()
            val fuel = ship("TESTER-1").fuel.current

            // when
            val nav = post("$SHIP/navigate", "waypointSymbol" to target).read<Nav>("nav")

            // then
            nav.status shouldBe NavStatus.IN_TRANSIT
            (ship("TESTER-1").fuel.current < fuel) shouldBe true
            post("$SHIP/dock").errorCode shouldBe 4214
            post("$SHIP/navigate", "waypointSymbol" to nav.route.origin.symbol).errorCode shouldBe 4214
            clock.current = nav.route.arrival
            ship("TESTER-1").nav.status shouldBe NavStatus.IN_ORBIT
        }

    @Test
    fun `should travel faster when time runs faster`() {
        // when
        val durations =
            listOf(1.0, 10.0).map { scale ->
                var seconds = 0L
                playing(Settings(seed = 7, accountToken = ACCOUNT, systems = 20, timeScale = scale)) {
                    register()
                    post("$SHIP/orbit")
                    val route = post("$SHIP/navigate", "waypointSymbol" to asteroid()).read<Nav>("nav").route
                    seconds = (route.arrival - route.departureTime).inWholeSeconds
                }
                seconds
            }

        // then
        durations[1] shouldBe durations[0] / 10
    }

    @Test
    fun `should refuse the flight when it is not possible`() =
        playing {
            // given
            register()
            post("$SHIP/orbit")
            val here = ship("TESTER-1").nav.waypointSymbol
            val gate = home().first { it.type == "JUMP_GATE" }.symbol
            val foreign = world.play { all(Kinds.waypoint).keys.first { !it.startsWith(here.systemOf()) } }

            // when & then
            post("$SHIP/navigate", "waypointSymbol" to here).errorCode shouldBe 4204
            post("$SHIP/navigate", "waypointSymbol" to foreign).errorCode shouldBe 4202
            post("$SHIP/navigate", "waypointSymbol" to "X1-NONE").errorCode shouldBe 4201
            post("$SHIP/warp", "waypointSymbol" to foreign).errorCode shouldBe 4241
            post("$SHIP/jump", "waypointSymbol" to gate).errorCode shouldBe 4254
            change("TESTER-1") { it.copy(fuel = Fuel(1, 400)) }
            post("$SHIP/navigate", "waypointSymbol" to gate).errorCode shouldBe 4203
            call("PATCH", "$SHIP/nav", "flightMode" to "DRIFT").status shouldBe 200
            post("$SHIP/navigate", "waypointSymbol" to gate).status shouldBe 200
            call("PATCH", "$SHIP/nav", "flightMode" to "TELEPORT").status shouldBe 422
            post("/my/ships/TESTER-2/dock").status shouldBe 200
            post("/my/ships/TESTER-2/navigate", "waypointSymbol" to gate).errorCode shouldBe 4236
        }

    @Test
    fun `should keep the jump gate closed when it is under construction`() =
        playing {
            // given
            register()
            val gate = home().first { it.type == "JUMP_GATE" }.symbol
            val target = world.play { checkNotNull(find(Kinds.gate, gate)).connections.first() }
            place("TESTER-1", gate, NavStatus.IN_ORBIT)

            // when & then
            post("$SHIP/jump", "waypointSymbol" to target).errorCode shouldBe 4256
        }

    @Test
    fun `should fill the tank when fuel comes from the market or the cargo`() =
        playing {
            // given
            register()
            val market = home().first { it.has("MARKETPLACE") }.symbol
            place("TESTER-1", market)
            change("TESTER-1") { it.copy(fuel = Fuel(100, 400)) }
            give("TESTER-1", "FUEL", 1)
            val credits = get("/my/agent").read<Agent>().credits

            // when & then
            call("POST", "$SHIP/refuel", body = """{"units":100,"fromCargo":true}""").read<Fuel>("fuel").current shouldBe 200
            get("/my/agent").read<Agent>().credits shouldBe credits
            ship("TESTER-1").cargo.units shouldBe 0
            val paid = post("$SHIP/refuel").read<MarketTransaction>("transaction")
            paid.units shouldBe 2
            ship("TESTER-1").fuel.current shouldBe 400
            get("/my/agent").read<Agent>().credits shouldBe credits - paid.totalPrice
        }

    @Test
    fun `should mine only a good of the survey when a survey is used`() =
        playing {
            // given
            register()
            place("TESTER-1", asteroid(), NavStatus.IN_ORBIT)
            val survey = post("$SHIP/survey").read<List<Survey>>("surveys").first()

            // when & then
            post("$SHIP/extract").status shouldBe 409
            clock.advance(5.minutes)
            val changed = survey.copy(deposits = listOf(Symbol("DIAMONDS")))
            call("POST", "$SHIP/extract/survey", body = gameJson.encodeToString(changed)).errorCode shouldBe 4220
            val mined = call("POST", "$SHIP/extract/survey", body = gameJson.encodeToString(survey)).read<Extraction>("extraction")
            survey.deposits.map { it.symbol } shouldContain mined.yield.symbol
            ship("TESTER-1").unitsOf(mined.yield.symbol) shouldBe mined.yield.units
            clock.advance(2.hours)
            call("POST", "$SHIP/extract/survey", body = gameJson.encodeToString(survey)).errorCode shouldBe 4221
        }

    @Test
    fun `should count the cooldown down when time passes`() =
        playing {
            // given
            register()
            place("TESTER-1", asteroid(), NavStatus.IN_ORBIT)

            // when
            val cooldown = post("$SHIP/extract").read<Cooldown>("cooldown")
            clock.advance(10.seconds)

            // then
            get("$SHIP/cooldown").read<Cooldown>().remainingSeconds shouldBe cooldown.totalSeconds - 10
            clock.advance(cooldown.totalSeconds.seconds)
            get("$SHIP/cooldown").status shouldBe 204
        }

    private suspend fun TestGame.extractAgain(): Reply {
        change("TESTER-1") { it.copy(cooldown = Cooldown(it.symbol), cargo = Cargo(40)) }
        return post("$SHIP/extract")
    }

    @Test
    fun `should warn and then close an asteroid when it is mined too fast`() =
        playing {
            // given
            register()
            place("TESTER-1", home().first { it.type == "ASTEROID" }.symbol, NavStatus.IN_ORBIT)

            // when
            val modifiers = List(10) { extractAgain().read<List<Trait>>("modifiers").map { it.symbol } }

            // then
            modifiers.first() shouldBe emptyList()
            modifiers[7] shouldBe listOf("CRITICAL_LIMIT")
            modifiers.last() shouldBe listOf("UNSTABLE")
            extractAgain().errorCode shouldBe 4253
            clock.advance(5.minutes)
            extractAgain().status shouldBe 201
        }

    @Test
    fun `should report the damage when an event hits the ship`() =
        playing {
            // given
            register()
            place("TESTER-1", asteroid(), NavStatus.IN_ORBIT)
            var events = emptyList<ConditionEvent>()

            // when
            while (events.isEmpty()) {
                clock.advance(1.minutes)
                events = extractAgain().read("events")
            }
            val ship = ship("TESTER-1")

            // then
            minOf(ship.frame.condition, ship.reactor.condition, ship.engine.condition) shouldBeLessThan 1.0
        }

    @Test
    fun `should arrive earlier when the ship speeds up in transit`() =
        playing {
            // given
            register()
            post("$SHIP/orbit")
            val before = post("$SHIP/navigate", "waypointSymbol" to asteroid()).read<Nav>("nav").route.arrival

            // when
            val faster = call("PATCH", "$SHIP/nav", "flightMode" to "BURN")

            // then
            (faster.read<Nav>("nav").route.arrival < before) shouldBe true
            call("PATCH", "$SHIP/nav", "flightMode" to "DRIFT").errorCode shouldBe 4269
        }

    @Test
    fun `should charge fuel for the distance left when the ship speeds up twice`() =
        playing {
            // given
            register()
            post("$SHIP/orbit")
            call("PATCH", "$SHIP/nav", "flightMode" to "DRIFT")
            val start = ship("TESTER-1").nav.waypointSymbol
            val target = home().first { it.type == "JUMP_GATE" }
            world.play {
                val origin = waypoint(start)
                put(Kinds.waypoint, target.symbol, WaypointRecord(target.copy(x = origin.x + 100, y = origin.y)))
            }
            post("$SHIP/navigate", "waypointSymbol" to target.symbol)
            clock.advance(362.seconds)

            // when & then
            call("PATCH", "$SHIP/nav", "flightMode" to "CRUISE").read<Fuel>("fuel").current shouldBe 349
            call("PATCH", "$SHIP/nav", "flightMode" to "BURN").read<Fuel>("fuel").current shouldBe 299
        }

    @Test
    fun `should speed up without fuel when the ship has no tank`() =
        playing {
            // given
            register()
            post("/my/ships/TESTER-2/orbit")
            post("/my/ships/TESTER-2/navigate", "waypointSymbol" to asteroid())

            // when & then
            call("PATCH", "/my/ships/TESTER-2/nav", "flightMode" to "BURN").status shouldBe 200
        }

    @Test
    fun `should charge for the distance between the systems when a warp is sped up`() =
        playing {
            // given
            register()
            val length =
                world.play {
                    val ship = ship("TESTER", "TESTER-1")
                    val here = routeWaypoint(ship.nav.waypointSymbol)
                    val home = system(here.systemSymbol)
                    val other = all(Kinds.system).values.first { it.symbol != home.symbol }
                    val there = routeWaypoint(other.waypoints.first().symbol)
                    val length = distance(home.x, home.y, other.x, other.y).roundToInt()
                    val nav =
                        Nav(
                            other.symbol,
                            there.symbol,
                            Route(there, here, now, now + (15 + length).seconds),
                            NavStatus.IN_TRANSIT,
                            "CRUISE",
                        )
                    save(ship.copy(nav = nav, fuel = Fuel(9000, 9000), engine = ship.engine.copy(speed = 25)))
                    length
                }

            // when & then
            call("PATCH", "$SHIP/nav", "flightMode" to "BURN").read<Fuel>("fuel").current shouldBe 9000 - length
        }

    @Test
    fun `should clear the warning when the asteroid recovers`() =
        playing {
            // given
            register()
            val asteroid = home().first { it.type == "ASTEROID" }.symbol
            place("TESTER-1", asteroid, NavStatus.IN_ORBIT)
            repeat(10) { extractAgain() }
            val path = "/systems/${asteroid.systemOf()}/waypoints/$asteroid"

            // when & then
            get(path).read<Waypoint>().modifiers.map { it.symbol } shouldBe listOf("UNSTABLE")
            clock.advance(10.minutes)
            get(path).read<Waypoint>().modifiers shouldBe emptyList()
        }

    @Test
    fun `should refuse the work when the place or the equipment is wrong`() =
        playing {
            // given
            register()
            val planet = home().first { it.type == "PLANET" }.symbol
            place("TESTER-1", planet, NavStatus.IN_ORBIT)

            // when & then
            post("$SHIP/extract").errorCode shouldBe 4205
            post("$SHIP/siphon").errorCode shouldBe 4259
            post("$SHIP/chart").errorCode shouldBe 4230
            post("$SHIP/refine", "produce" to "IRON").errorCode shouldBe 4239
            post("/my/ships/TESTER-2/orbit").status shouldBe 200
            post("/my/ships/TESTER-2/extract").errorCode shouldBe 4243
            post("/my/ships/TESTER-2/scan/ships").errorCode shouldBe 4215
            place("TESTER-1", asteroid(), NavStatus.IN_ORBIT)
            give("TESTER-1", "IRON", 40)
            post("$SHIP/extract").errorCode shouldBe 4228
        }

    @Test
    fun `should not scan a ship when it is still in transit`() =
        playing {
            // given
            register()
            val (here, there) = home().filter { it.type == "ASTEROID" }.map { it.symbol }
            place("TESTER-1", here, NavStatus.IN_ORBIT)
            change("TESTER-1") { it.copy(mounts = it.mounts + Catalog.mounts.getValue("MOUNT_SENSOR_ARRAY_I")) }
            place("TESTER-2", there, NavStatus.IN_ORBIT)
            post("/my/ships/TESTER-2/navigate", "waypointSymbol" to here).status shouldBe 200

            // when
            val scanned = post("/my/ships/TESTER-1/scan/ships")

            // then
            scanned.status shouldBe 201
            scanned.read<List<ScannedShip>>("ships") shouldHaveSize 0
        }

    @Test
    fun `should show the traits when an unknown waypoint is charted`() =
        playing {
            // given
            register()
            val unknown = world.play { all(Kinds.waypoint).values.first { it.waypoint.chart == null }.waypoint }
            val path = "/systems/${unknown.systemSymbol}/waypoints/${unknown.symbol}"

            // when & then
            get(path).read<Waypoint>().traits.map { it.symbol } shouldBe listOf("UNCHARTED")
            place("TESTER-1", unknown.symbol)
            post("$SHIP/chart").status shouldBe 201
            get(path).read<Waypoint>().traits shouldHaveSize unknown.traits.size - 1
        }
}
