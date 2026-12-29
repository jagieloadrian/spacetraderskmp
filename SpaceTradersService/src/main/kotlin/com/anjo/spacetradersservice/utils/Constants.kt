package com.anjo.spacetradersservice.utils

import com.anjo.spacetradersservice.generated.models.ShipModule.Symbol.MODULE_FUEL_REFINERY_I
import com.anjo.spacetradersservice.generated.models.ShipModule.Symbol.MODULE_GAS_PROCESSOR_I
import com.anjo.spacetradersservice.generated.models.ShipModule.Symbol.MODULE_MICRO_REFINERY_I
import com.anjo.spacetradersservice.generated.models.ShipModule.Symbol.MODULE_ORE_REFINERY_I
import com.anjo.spacetradersservice.generated.models.ShipModule.Symbol.MODULE_WARP_DRIVE_I
import com.anjo.spacetradersservice.generated.models.ShipModule.Symbol.MODULE_WARP_DRIVE_II
import com.anjo.spacetradersservice.generated.models.ShipModule.Symbol.MODULE_WARP_DRIVE_III
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_GAS_SIPHON_I
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_GAS_SIPHON_II
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_GAS_SIPHON_III
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_MINING_LASER_I
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_MINING_LASER_II
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_MINING_LASER_III
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_SENSOR_ARRAY_I
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_SENSOR_ARRAY_II
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_SENSOR_ARRAY_III
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_SURVEYOR_I
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_SURVEYOR_II
import com.anjo.spacetradersservice.generated.models.ShipMount.Symbol.MOUNT_SURVEYOR_III

object Constants {
    const val BEARER_PREFIX = "Bearer"
    const val MAX_PAGE_SIZE = 20

    val REFINERY_MODULES = listOf(MODULE_MICRO_REFINERY_I, MODULE_ORE_REFINERY_I, MODULE_FUEL_REFINERY_I)
    val SURVEYOR_MOUNTS = listOf(MOUNT_SURVEYOR_I, MOUNT_SURVEYOR_II, MOUNT_SURVEYOR_III)
    val GAS_SIPHON_MOUNTS = listOf(MOUNT_GAS_SIPHON_I, MOUNT_GAS_SIPHON_II, MOUNT_GAS_SIPHON_III)
    val GAS_SIPHON_MODULES = listOf(MODULE_GAS_PROCESSOR_I)
    val EXTRACT_MOUNTS =
        listOf(
            MOUNT_GAS_SIPHON_I,
            MOUNT_GAS_SIPHON_II,
            MOUNT_GAS_SIPHON_III,
            MOUNT_MINING_LASER_I,
            MOUNT_MINING_LASER_II,
            MOUNT_MINING_LASER_III,
        )
    val WARP_MODULES = listOf(MODULE_WARP_DRIVE_I, MODULE_WARP_DRIVE_II, MODULE_WARP_DRIVE_III)
    val SENSOR_MOUNTS = listOf(MOUNT_SENSOR_ARRAY_I, MOUNT_SENSOR_ARRAY_II, MOUNT_SENSOR_ARRAY_III)
}
