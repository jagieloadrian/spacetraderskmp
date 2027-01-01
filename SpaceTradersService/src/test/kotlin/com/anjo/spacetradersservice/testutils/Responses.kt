package com.anjo.spacetradersservice.testutils

import io.restassured.response.ValidatableResponse

fun ValidatableResponse.field(
    path: String,
    check: (Any?) -> Unit,
): ValidatableResponse = also { check(it.extract().path(path)) }
