package com.anjo.spacetradersservice.utils

import com.anjo.spacetradersservice.generated.models.ShipModule
import com.anjo.spacetradersservice.generated.models.ShipMount
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.Arguments.arguments
import org.junit.jupiter.params.provider.MethodSource

class ConstantsTest {
    @ParameterizedTest(name = "{0}")
    @MethodSource("moduleGroups")
    fun `should list every module of the family when compared with the API specification`(
        family: Regex,
        actual: List<ShipModule.Symbol>,
    ) {
        // given
        val expected = ShipModule.Symbol.entries.filter { family.matches(it.value) }

        // when & then
        actual shouldContainExactlyInAnyOrder expected
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("mountGroups")
    fun `should list every mount of the family when compared with the API specification`(
        family: Regex,
        actual: List<ShipMount.Symbol>,
    ) {
        // given
        val expected = ShipMount.Symbol.entries.filter { family.matches(it.value) }

        // when & then
        actual shouldContainExactlyInAnyOrder expected
    }

    companion object {
        @JvmStatic
        fun moduleGroups(): List<Arguments> =
            listOf(
                arguments(Regex("MODULE_\\w+_REFINERY_I+"), Constants.REFINERY_MODULES),
                arguments(Regex("MODULE_GAS_PROCESSOR_I+"), Constants.GAS_SIPHON_MODULES),
                arguments(Regex("MODULE_WARP_DRIVE_I+"), Constants.WARP_MODULES),
            )

        @JvmStatic
        fun mountGroups(): List<Arguments> =
            listOf(
                arguments(Regex("MOUNT_SURVEYOR_I+"), Constants.SURVEYOR_MOUNTS),
                arguments(Regex("MOUNT_GAS_SIPHON_I+"), Constants.GAS_SIPHON_MOUNTS),
                arguments(Regex("MOUNT_(GAS_SIPHON|MINING_LASER)_I+"), Constants.EXTRACT_MOUNTS),
                arguments(Regex("MOUNT_SENSOR_ARRAY_I+"), Constants.SENSOR_MOUNTS),
            )
    }
}
