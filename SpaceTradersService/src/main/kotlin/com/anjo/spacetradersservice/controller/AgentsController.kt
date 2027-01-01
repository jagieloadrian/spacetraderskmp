package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.automation.ResetService
import com.anjo.spacetradersservice.configuration.AgentToken
import com.anjo.spacetradersservice.generated.models.Agent
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.security.Principal

@RestController
@RequestMapping("/api/agents")
class AgentsController(
    private val resetService: ResetService,
) {
    @GetMapping("/me")
    suspend fun getMyAgent(
        @AgentToken token: String,
        principal: Principal,
    ): Agent = resetService.getCurrentAgent(principal.name, token)
}
