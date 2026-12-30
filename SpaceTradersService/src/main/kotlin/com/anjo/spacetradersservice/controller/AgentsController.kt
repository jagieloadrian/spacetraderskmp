package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.automation.ResetService
import com.anjo.spacetradersservice.configuration.AgentToken
import com.anjo.spacetradersservice.generated.models.Agent
import com.anjo.spacetradersservice.generated.models.AgentsResponse
import com.anjo.spacetradersservice.service.AgentsService
import com.anjo.spacetradersservice.service.RegisteredAgentService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.reactive.function.client.WebClientResponseException
import java.security.Principal

@RestController
@RequestMapping("/api/agents")
class AgentsController(
    val agentsService: AgentsService,
    private val resetService: ResetService,
    private val registeredAgentService: RegisteredAgentService,
) {
    @GetMapping
    suspend fun getAllAgents(
        @RequestParam(required = false) page: Int = 1,
    ): AgentsResponse = agentsService.getAgents(page)

    @GetMapping("/{agentId}")
    suspend fun findExternalAgent(
        @PathVariable agentId: String,
    ): Agent = agentsService.getExternalAgent(agentId)

    @GetMapping("/me")
    suspend fun getMyAgent(
        @AgentToken token: String,
        principal: Principal,
    ): Agent =
        try {
            agentsService.getMyAgent(token)
        } catch (_: WebClientResponseException.Unauthorized) {
            resetService.handleRejectedToken(principal.name)
            agentsService.getMyAgent(registeredAgentService.getActiveToken(principal.name))
        }
}
