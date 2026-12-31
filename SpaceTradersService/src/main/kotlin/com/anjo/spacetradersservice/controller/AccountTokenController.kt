package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.service.AccountTokenService
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

class AccountTokenRequest(
    val token: String,
)

data class AccountTokenState(
    val configured: Boolean,
    val editable: Boolean,
)

@RestController
@RequestMapping("/api/account-token")
class AccountTokenController(
    private val accountTokenService: AccountTokenService,
) {
    @GetMapping
    suspend fun getState() = AccountTokenState(accountTokenService.find() != null, accountTokenService.editable)

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    suspend fun save(
        @RequestBody request: AccountTokenRequest,
    ) {
        accountTokenService.save(request.token.trim())
    }
}
