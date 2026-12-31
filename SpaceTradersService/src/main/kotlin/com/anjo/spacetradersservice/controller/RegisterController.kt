package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.generated.models.RegisterRequest
import com.anjo.spacetradersservice.model.dto.RegistrationResult
import com.anjo.spacetradersservice.service.RegisterService
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.security.Principal

@RestController
@RequestMapping("/api/register")
class RegisterController(
    private val registerService: RegisterService,
) {
    @PostMapping
    suspend fun register(
        @RequestBody request: RegisterRequest,
        principal: Principal,
    ): RegistrationResult = registerService.registerNewUser(request, principal.name)
}
