package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.FakeBackend
import com.anjo.spacetraders.Samples
import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.on
import com.anjo.spacetraders.pageOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
abstract class ViewModelTest {
    protected val backend =
        FakeBackend()
            .on("GET /api/agents/me", Samples.agent)
            .on("GET /api/fleet", pageOf(Samples.ship))
            .on("GET /api/fleet/ORION-1", Samples.dockedShip)
            .on("GET /api/contracts", pageOf(Samples.contract))
            .on("GET /api/solar-system", Samples.systems)
            .on("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-H50", Samples.waypoint)
            .on("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-H50/market", Samples.market)
            .on("GET /api/solar-system/X1-UA6/waypoints/X1-UA6-H50/shipyard", Samples.shipyard)
            .on("GET /api/automation/bots", emptyList<Bot>())
            .on("GET /api/market/places/X1-UA6", Samples.places)
            .on("GET /api/market/supply-chain", mapOf("IRON" to listOf("IRON_ORE")))

    @BeforeTest
    fun useMainThread() = Dispatchers.setMain(Dispatchers.Default.limitedParallelism(1))

    @AfterTest
    fun releaseMainThread() = Dispatchers.resetMain()

    protected suspend fun <T> Flow<T>.await(wanted: (T) -> Boolean = { true }): T =
        withContext(Dispatchers.Default) { withTimeout(5.seconds) { first(wanted) } }

    protected fun sent(route: String) = backend.requests.count { "${it.method} ${it.path}" == route }
}
