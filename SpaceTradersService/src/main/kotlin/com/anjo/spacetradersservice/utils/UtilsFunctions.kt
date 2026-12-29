package com.anjo.spacetradersservice.utils

import com.anjo.spacetradersservice.utils.Constants.BEARER_PREFIX

fun prepareToken(token: String): String = "$BEARER_PREFIX $token"

fun systemOf(waypointSymbol: String): String = waypointSymbol.substringBeforeLast('-')
