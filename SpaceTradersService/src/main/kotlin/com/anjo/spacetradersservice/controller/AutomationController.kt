package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.automation.BotService
import com.anjo.spacetradersservice.automation.ResetService
import com.anjo.spacetradersservice.configuration.AgentToken
import com.anjo.spacetradersservice.model.BotTask
import com.anjo.spacetradersservice.model.ShipBot
import com.anjo.spacetradersservice.service.AgentsService
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.security.Principal
import java.time.Instant

data class BotRequest(
    val task: BotTask,
)

data class BotResponse(
    val shipSymbol: String,
    val task: BotTask,
    val active: Boolean,
    val status: String,
    val updatedAt: Instant,
)

data class RegistrationSettings(
    val enabled: Boolean,
    val symbol: String? = null,
    val faction: String? = null,
)

@RestController
@RequestMapping("/api/automation")
class AutomationController(
    private val botService: BotService,
    private val resetService: ResetService,
    private val agentsService: AgentsService,
) {
    @GetMapping("/bots")
    suspend fun getBots(principal: Principal): List<BotResponse> = botService.list(principal.name).map { it.toResponse() }

    @PutMapping("/bots/{shipId}")
    suspend fun startBot(
        @PathVariable shipId: String,
        @RequestBody request: BotRequest,
        principal: Principal,
    ): BotResponse = botService.start(principal.name, shipId, request.task).toResponse()

    @DeleteMapping("/bots/{shipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    suspend fun stopBot(
        @PathVariable shipId: String,
        principal: Principal,
    ) {
        botService.stop(principal.name, shipId)
    }

    @GetMapping("/registration")
    suspend fun getRegistration(principal: Principal): RegistrationSettings =
        resetService.find(principal.name)?.let { RegistrationSettings(true, it.symbol, it.faction) }
            ?: RegistrationSettings(false)

    @PutMapping("/registration")
    suspend fun enableRegistration(
        @AgentToken token: String,
        principal: Principal,
    ): RegistrationSettings {
        val agent = agentsService.getMyAgent(token)
        resetService.enable(principal.name, agent.symbol, agent.startingFaction)
        return RegistrationSettings(true, agent.symbol, agent.startingFaction)
    }

    @DeleteMapping("/registration")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    suspend fun disableRegistration(principal: Principal) {
        resetService.disable(principal.name)
    }

    private fun ShipBot.toResponse() = BotResponse(shipSymbol, task, active, status, updatedAt)
}
