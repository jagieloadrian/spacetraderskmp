package com.anjo.spacetradersserver.validation

import com.anjo.spacetradersserver.CargoRequest
import com.anjo.spacetradersserver.Catalog
import com.anjo.spacetradersserver.DeliveryRequest
import com.anjo.spacetradersserver.RefuelRequest
import io.ktor.server.plugins.requestvalidation.RequestValidationConfig
import io.ktor.server.plugins.requestvalidation.ValidationResult

fun RequestValidationConfig.requestRules() {
    validate<CargoRequest> { request ->
        resultOf(
            unitsProblem(request.units),
            "The trade good ${request.symbol} does not exist".takeUnless { Catalog.isGood(request.symbol) },
        )
    }
    validate<DeliveryRequest> { resultOf(unitsProblem(it.units)) }
    validate<RefuelRequest> { request -> resultOf(request.units?.let(::unitsProblem)) }
}

private fun unitsProblem(units: Int) = "The number of units must be positive".takeIf { units <= 0 }

private fun resultOf(vararg problems: String?): ValidationResult {
    val found = problems.filterNotNull()
    return if (found.isEmpty()) ValidationResult.Valid else ValidationResult.Invalid(found)
}
