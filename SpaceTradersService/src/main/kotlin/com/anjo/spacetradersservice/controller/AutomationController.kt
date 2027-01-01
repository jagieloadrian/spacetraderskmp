package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.automation.BotService
import com.anjo.spacetradersservice.automation.ResetService
import com.anjo.spacetradersservice.automation.ShipOperations
import com.anjo.spacetradersservice.configuration.AgentToken
import com.anjo.spacetradersservice.model.dto.BotRequest
import com.anjo.spacetradersservice.model.dto.BotResponse
import com.anjo.spacetradersservice.model.dto.RegistrationSettings
import com.anjo.spacetradersservice.model.dto.toResponse
import com.anjo.spacetradersservice.service.AgentsService
import jakarta.validation.constraints.Size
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

@RestController
@RequestMapping("/api/automation")
class AutomationController(
    private val botService: BotService,
    private val resetService: ResetService,
    private val agentsService: AgentsService,
    private val operations: ShipOperations,
) {
    @GetMapping("/bots")
    suspend fun getBots(principal: Principal): List<BotResponse> = botService.list(principal.name).map { it.toResponse() }

    @PutMapping("/bots/{shipId}")
    suspend fun startBot(
        @PathVariable @Size(max = 255) shipId: String,
        @RequestBody request: BotRequest,
        @AgentToken token: String,
        principal: Principal,
    ): BotResponse {
        operations.ship(shipId, token)
        return botService.start(principal.name, shipId, request.task).toResponse()
    }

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
}
