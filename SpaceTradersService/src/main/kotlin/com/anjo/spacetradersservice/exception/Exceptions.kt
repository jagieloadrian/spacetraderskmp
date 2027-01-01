package com.anjo.spacetradersservice.exception

sealed class SpaceTraderException(
    message: String,
) : RuntimeException(message)

class NonSpaceTraderValidException(
    message: String,
) : SpaceTraderException(message)

class NoActiveAgentException(
    message: String,
) : SpaceTraderException(message)

class NonValidActionException(
    message: String,
) : SpaceTraderException(message)

class MissingAccountTokenException(
    message: String,
) : SpaceTraderException(message)

class AgentAlreadyRegisteredException(
    message: String,
) : SpaceTraderException(message)

class UnreadableTokenException(
    message: String,
) : SpaceTraderException(message)

class TokenNotSavedException(
    message: String,
) : SpaceTraderException(message)
