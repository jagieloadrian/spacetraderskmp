package com.anjo.spacetradersserver

import kotlin.math.roundToInt

private val ROMAN_NUMERALS = setOf("I", "II", "III")

fun readable(symbol: String): String =
    symbol
        .split('_')
        .joinToString(" ") { if (it in ROMAN_NUMERALS) it else it.lowercase() }
        .replaceFirstChar { it.uppercase() }

fun described(
    symbol: String,
    kind: String = "Trade good",
) = Trait(symbol, readable(symbol), "$kind: ${readable(symbol).replaceFirstChar { it.lowercase() }}.")

data class ShipModel(
    val type: String,
    val role: String,
    val frame: Frame,
    val reactor: Reactor,
    val engine: Engine,
    val modules: List<Module>,
    val mounts: List<Mount>,
) {
    val crew =
        listOf(frame.requirements, reactor.requirements, engine.requirements).sumOf { it.crew } + mounts.sumOf { it.requirements.crew }
    val value = componentValue(frame.symbol, reactor.symbol, engine.symbol, modules, mounts)
}

fun componentValue(
    frame: String,
    reactor: String,
    engine: String,
    modules: List<Module>,
    mounts: List<Mount>,
) = (listOf(frame, reactor, engine) + modules.map { it.symbol } + mounts.map { it.symbol }).sumOf { Catalog.price(it) }

object Catalog {
    private val goodPrices =
        parse(
            """
            ICE_WATER 14; QUARTZ_SAND 20; SILICON_CRYSTALS 34; AMMONIA_ICE 38; HYDROCARBON 36; LIQUID_HYDROGEN 32; LIQUID_NITROGEN 34
            IRON_ORE 45; COPPER_ORE 52; ALUMINUM_ORE 58; SILVER_ORE 86; GOLD_ORE 96; PLATINUM_ORE 120; URANITE_ORE 190; MERITIUM_ORE 320
            PRECIOUS_STONES 90; DIAMONDS 150; FUEL 72; IRON 150; COPPER 170; ALUMINUM 185; SILVER 270; GOLD 300; PLATINUM 370; URANITE 620
            MERITIUM 1050; PLASTICS 210; FERTILIZERS 190; POLYNUCLEOTIDES 260; FABRICS 420; FOOD 380; EXPLOSIVES 290; AMMUNITION 330
            MACHINERY 480; ELECTRONICS 560; MICROPROCESSORS 620; EQUIPMENT 640; CLOTHING 900; JEWELRY 1300; MEDICINE 1150; DRUGS 1000
            FIREARMS 1050; ASSAULT_RIFLES 1500; FAB_MATS 900; SHIP_PLATING 1250; SHIP_PARTS 2100; ADVANCED_CIRCUITRY 2300
            LAB_INSTRUMENTS 2200; BIOCOMPOSITES 1700; ANTIMATTER 4800
            """,
        )
    private val componentPrices =
        parse(
            """
            FRAME_PROBE 14000; FRAME_DRONE 22000; FRAME_SHUTTLE 60000; FRAME_LIGHT_FREIGHTER 180000; FRAME_MINER 120000
            FRAME_INTERCEPTOR 160000; FRAME_EXPLORER 420000; FRAME_FRIGATE 350000; FRAME_HEAVY_FREIGHTER 700000; FRAME_BULK_FREIGHTER 1500000
            REACTOR_SOLAR_I 5000; REACTOR_CHEMICAL_I 9000; REACTOR_FISSION_I 48000; REACTOR_FUSION_I 95000
            ENGINE_IMPULSE_DRIVE_I 4000; ENGINE_ION_DRIVE_I 22000; ENGINE_ION_DRIVE_II 65000; ENGINE_HYPER_DRIVE_I 120000
            MODULE_CARGO_HOLD_I 6000; MODULE_CARGO_HOLD_II 24000; MODULE_CARGO_HOLD_III 60000; MODULE_CREW_QUARTERS_I 5000
            MODULE_MINERAL_PROCESSOR_I 7000; MODULE_GAS_PROCESSOR_I 7000; MODULE_ORE_REFINERY_I 90000; MODULE_FUEL_REFINERY_I 80000
            MODULE_JUMP_DRIVE_I 80000; MODULE_WARP_DRIVE_I 150000; MODULE_SHIELD_GENERATOR_I 40000
            MOUNT_MINING_LASER_I 9000; MOUNT_MINING_LASER_II 38000; MOUNT_MINING_LASER_III 110000; MOUNT_GAS_SIPHON_I 9000
            MOUNT_GAS_SIPHON_II 34000; MOUNT_GAS_SIPHON_III 95000; MOUNT_SURVEYOR_I 10000; MOUNT_SURVEYOR_II 36000; MOUNT_SURVEYOR_III 100000
            MOUNT_SENSOR_ARRAY_I 8000; MOUNT_SENSOR_ARRAY_II 30000; MOUNT_LASER_CANNON_I 26000; MOUNT_TURRET_I 20000
            """,
        )

    val supplyChain: Map<String, List<String>> =
        """
        IRON<IRON_ORE; COPPER<COPPER_ORE; ALUMINUM<ALUMINUM_ORE; SILVER<SILVER_ORE; GOLD<GOLD_ORE; PLATINUM<PLATINUM_ORE
        URANITE<URANITE_ORE; MERITIUM<MERITIUM_ORE; FUEL<HYDROCARBON; PLASTICS<LIQUID_HYDROGEN; FERTILIZERS<LIQUID_NITROGEN
        POLYNUCLEOTIDES<LIQUID_HYDROGEN,LIQUID_NITROGEN; FABRICS<FERTILIZERS; FOOD<FERTILIZERS; EXPLOSIVES<LIQUID_HYDROGEN,LIQUID_NITROGEN
        AMMUNITION<IRON,LIQUID_NITROGEN; MACHINERY<IRON; ELECTRONICS<SILICON_CRYSTALS,COPPER; MICROPROCESSORS<SILICON_CRYSTALS,COPPER
        EQUIPMENT<ALUMINUM,PLASTICS; CLOTHING<FABRICS; JEWELRY<GOLD,SILVER,PRECIOUS_STONES,DIAMONDS; MEDICINE<FABRICS,POLYNUCLEOTIDES
        DRUGS<AMMONIA_ICE,POLYNUCLEOTIDES; FIREARMS<IRON,AMMUNITION; ASSAULT_RIFLES<ALUMINUM,AMMUNITION; FAB_MATS<IRON,QUARTZ_SAND
        SHIP_PLATING<ALUMINUM,MACHINERY; SHIP_PARTS<EQUIPMENT,ELECTRONICS; ADVANCED_CIRCUITRY<ELECTRONICS,MICROPROCESSORS
        LAB_INSTRUMENTS<ELECTRONICS,EQUIPMENT; BIOCOMPOSITES<FABRICS,POLYNUCLEOTIDES
        """.entries()
            .associate { entry -> entry.substringBefore('<') to entry.substringAfter('<').split(',') }

    val deposits: Map<String, List<String>> =
        mapOf(
            "MINERAL_DEPOSITS" to listOf("QUARTZ_SAND", "SILICON_CRYSTALS", "ICE_WATER", "AMMONIA_ICE", "PRECIOUS_STONES", "DIAMONDS"),
            "COMMON_METAL_DEPOSITS" to listOf("IRON_ORE", "COPPER_ORE", "ALUMINUM_ORE", "QUARTZ_SAND", "SILICON_CRYSTALS", "ICE_WATER"),
            "PRECIOUS_METAL_DEPOSITS" to listOf("SILVER_ORE", "GOLD_ORE", "PLATINUM_ORE", "COPPER_ORE", "QUARTZ_SAND"),
            "RARE_METAL_DEPOSITS" to listOf("URANITE_ORE", "MERITIUM_ORE", "PLATINUM_ORE", "ICE_WATER"),
        )
    val gases = listOf("HYDROCARBON", "LIQUID_HYDROGEN", "LIQUID_NITROGEN")

    val modules: Map<String, Module> =
        listOf(
            module("MODULE_CARGO_HOLD_I", capacity = 15, power = 1, crew = 0, slots = 1),
            module("MODULE_CARGO_HOLD_II", capacity = 40, power = 2, crew = 2, slots = 2),
            module("MODULE_CARGO_HOLD_III", capacity = 80, power = 4, crew = 4, slots = 3),
            module("MODULE_CREW_QUARTERS_I", capacity = 40, power = 1, crew = 2, slots = 1),
            module("MODULE_MINERAL_PROCESSOR_I", power = 1, crew = 0, slots = 2),
            module("MODULE_GAS_PROCESSOR_I", power = 1, crew = 0, slots = 2),
            module("MODULE_ORE_REFINERY_I", power = 6, crew = 8, slots = 3),
            module("MODULE_FUEL_REFINERY_I", power = 6, crew = 8, slots = 3),
            module("MODULE_JUMP_DRIVE_I", range = 500, power = 4, crew = 10, slots = 1),
            module("MODULE_WARP_DRIVE_I", range = 2000, power = 3, crew = 2, slots = 1),
            module("MODULE_SHIELD_GENERATOR_I", capacity = 100, power = 5, crew = 0, slots = 1),
        ).associateBy { it.symbol }

    val mounts: Map<String, Mount> =
        listOf(
            mount("MOUNT_MINING_LASER_I", strength = 3, power = 1, crew = 0),
            mount("MOUNT_MINING_LASER_II", strength = 5, power = 2, crew = 2),
            mount("MOUNT_MINING_LASER_III", strength = 10, power = 4, crew = 3),
            mount("MOUNT_GAS_SIPHON_I", strength = 10, power = 1, crew = 0),
            mount("MOUNT_GAS_SIPHON_II", strength = 20, power = 2, crew = 2),
            mount("MOUNT_GAS_SIPHON_III", strength = 40, power = 4, crew = 3),
            mount("MOUNT_SURVEYOR_I", strength = 1, power = 1, crew = 2, deposits = true),
            mount("MOUNT_SURVEYOR_II", strength = 2, power = 3, crew = 4, deposits = true),
            mount("MOUNT_SURVEYOR_III", strength = 3, power = 6, crew = 5, deposits = true),
            mount("MOUNT_SENSOR_ARRAY_I", strength = 1, power = 1, crew = 0),
            mount("MOUNT_SENSOR_ARRAY_II", strength = 4, power = 2, crew = 2),
            mount("MOUNT_LASER_CANNON_I", strength = 10, power = 2, crew = 1),
            mount("MOUNT_TURRET_I", strength = 10, power = 1, crew = 1),
        ).associateBy { it.symbol }

    private val frames: Map<String, Frame> =
        listOf(
            frame("FRAME_PROBE", slots = 0, mounting = 0, fuel = 0, power = 1, crew = 0),
            frame("FRAME_DRONE", slots = 3, mounting = 2, fuel = 100, power = 1, crew = 0),
            frame("FRAME_SHUTTLE", slots = 4, mounting = 1, fuel = 200, power = 2, crew = 2),
            frame("FRAME_LIGHT_FREIGHTER", slots = 6, mounting = 1, fuel = 600, power = 5, crew = 10),
            frame("FRAME_MINER", slots = 6, mounting = 3, fuel = 400, power = 3, crew = 8),
            frame("FRAME_INTERCEPTOR", slots = 2, mounting = 2, fuel = 500, power = 2, crew = 5),
            frame("FRAME_EXPLORER", slots = 8, mounting = 2, fuel = 800, power = 3, crew = 18),
            frame("FRAME_FRIGATE", slots = 8, mounting = 5, fuel = 400, power = 8, crew = 25),
            frame("FRAME_HEAVY_FREIGHTER", slots = 14, mounting = 1, fuel = 800, power = 12, crew = 40),
            frame("FRAME_BULK_FREIGHTER", slots = 24, mounting = 1, fuel = 1000, power = 20, crew = 60),
        ).associateBy { it.symbol }

    private val reactors: Map<String, Reactor> =
        listOf(
            reactor("REACTOR_SOLAR_I", 3, 0),
            reactor("REACTOR_CHEMICAL_I", 15, 3),
            reactor("REACTOR_FISSION_I", 31, 8),
            reactor("REACTOR_FUSION_I", 60, 14),
        ).associateBy { it.symbol }

    private val engines: Map<String, Engine> =
        listOf(
            engine("ENGINE_IMPULSE_DRIVE_I", speed = 9, power = 1, crew = 0),
            engine("ENGINE_ION_DRIVE_I", speed = 15, power = 3, crew = 3),
            engine("ENGINE_ION_DRIVE_II", speed = 36, power = 6, crew = 8),
            engine("ENGINE_HYPER_DRIVE_I", speed = 45, power = 8, crew = 10),
        ).associateBy { it.symbol }

    val ships: Map<String, ShipModel> =
        listOf(
            ship("SHIP_PROBE", "SATELLITE", "PROBE", "SOLAR_I", "IMPULSE_DRIVE_I"),
            ship(
                "SHIP_MINING_DRONE",
                "EXCAVATOR",
                "DRONE",
                "CHEMICAL_I",
                "IMPULSE_DRIVE_I",
                "CARGO_HOLD_I,MINERAL_PROCESSOR_I",
                "MINING_LASER_I",
            ),
            ship(
                "SHIP_SIPHON_DRONE",
                "EXCAVATOR",
                "DRONE",
                "CHEMICAL_I",
                "IMPULSE_DRIVE_I",
                "CARGO_HOLD_I,GAS_PROCESSOR_I",
                "GAS_SIPHON_I",
            ),
            ship("SHIP_SURVEYOR", "SURVEYOR", "DRONE", "CHEMICAL_I", "IMPULSE_DRIVE_I", "", "SURVEYOR_I"),
            ship("SHIP_LIGHT_SHUTTLE", "TRANSPORT", "SHUTTLE", "CHEMICAL_I", "ION_DRIVE_I", "CARGO_HOLD_II,CREW_QUARTERS_I"),
            ship(
                "SHIP_LIGHT_HAULER",
                "HAULER",
                "LIGHT_FREIGHTER",
                "FISSION_I",
                "ION_DRIVE_I",
                "CARGO_HOLD_III,CREW_QUARTERS_I",
                "TURRET_I",
            ),
            ship(
                "SHIP_ORE_HOUND",
                "EXCAVATOR",
                "MINER",
                "FISSION_I",
                "ION_DRIVE_I",
                "CARGO_HOLD_II,MINERAL_PROCESSOR_I,CREW_QUARTERS_I",
                "MINING_LASER_II,SURVEYOR_I",
            ),
            ship("SHIP_INTERCEPTOR", "INTERCEPTOR", "INTERCEPTOR", "FISSION_I", "ION_DRIVE_II", "CREW_QUARTERS_I", "LASER_CANNON_I"),
            ship(
                "SHIP_COMMAND_FRIGATE",
                "COMMAND",
                "FRIGATE",
                "FISSION_I",
                "ION_DRIVE_II",
                "CARGO_HOLD_II,CREW_QUARTERS_I,CREW_QUARTERS_I,MINERAL_PROCESSOR_I,GAS_PROCESSOR_I",
                "SENSOR_ARRAY_II,GAS_SIPHON_II,MINING_LASER_II,SURVEYOR_II",
            ),
            ship(
                "SHIP_EXPLORER",
                "EXPLORER",
                "EXPLORER",
                "FUSION_I",
                "ION_DRIVE_II",
                "CARGO_HOLD_II,CREW_QUARTERS_I,WARP_DRIVE_I,SHIELD_GENERATOR_I",
                "SENSOR_ARRAY_II,SURVEYOR_I",
            ),
            ship(
                "SHIP_HEAVY_FREIGHTER",
                "HAULER",
                "HEAVY_FREIGHTER",
                "FUSION_I",
                "ION_DRIVE_II",
                "CARGO_HOLD_III,CARGO_HOLD_III,CARGO_HOLD_III,CREW_QUARTERS_I,CREW_QUARTERS_I",
                "TURRET_I",
            ),
            ship(
                "SHIP_REFINING_FREIGHTER",
                "REFINERY",
                "HEAVY_FREIGHTER",
                "FUSION_I",
                "ION_DRIVE_I",
                "CARGO_HOLD_III,CARGO_HOLD_III,ORE_REFINERY_I,FUEL_REFINERY_I,CREW_QUARTERS_I,CREW_QUARTERS_I",
                "TURRET_I",
            ),
            ship(
                "SHIP_BULK_FREIGHTER",
                "HAULER",
                "BULK_FREIGHTER",
                "FUSION_I",
                "ION_DRIVE_I",
                "CARGO_HOLD_III,CARGO_HOLD_III,CARGO_HOLD_III,CARGO_HOLD_III,CARGO_HOLD_III,CARGO_HOLD_III,CREW_QUARTERS_I,CREW_QUARTERS_I",
                "TURRET_I",
            ),
        ).associateBy { it.type }

    val equipment = modules.keys + mounts.keys

    fun price(symbol: String): Int = goodPrices[symbol] ?: componentPrices[symbol] ?: gameError(4602, "$symbol is not traded")

    fun isGood(symbol: String) = symbol in goodPrices || symbol in equipment

    fun tradeVolume(symbol: String): Int =
        when {
            symbol in equipment -> 2
            symbol == "FUEL" -> 180
            else -> (6000.0 / price(symbol)).roundToInt().coerceIn(6, 60)
        }

    private fun String.entries() = split('\n', ';').map { it.trim() }.filter { it.isNotEmpty() }

    private fun parse(table: String) = table.entries().associate { it.substringBefore(' ') to it.substringAfter(' ').toInt() }

    private fun text(symbol: String) = described(symbol, "Ship component")

    private fun module(
        symbol: String,
        power: Int,
        crew: Int,
        slots: Int,
        capacity: Int? = null,
        range: Int? = null,
    ) = Module(symbol, text(symbol).name, text(symbol).description, capacity, range, Requirements(power, crew, slots))

    private fun mount(
        symbol: String,
        strength: Int,
        power: Int,
        crew: Int,
        deposits: Boolean = false,
    ) = Mount(symbol, text(symbol).name, text(symbol).description, strength, if (deposits) ORES else null, Requirements(power, crew))

    private fun frame(
        symbol: String,
        slots: Int,
        mounting: Int,
        fuel: Int,
        power: Int,
        crew: Int,
    ) = Frame(symbol, text(symbol).name, text(symbol).description, 1.0, 1.0, slots, mounting, fuel, Requirements(power, crew))

    private fun reactor(
        symbol: String,
        output: Int,
        crew: Int,
    ) = Reactor(symbol, text(symbol).name, text(symbol).description, 1.0, 1.0, output, Requirements(0, crew))

    private fun engine(
        symbol: String,
        speed: Int,
        power: Int,
        crew: Int,
    ) = Engine(symbol, text(symbol).name, text(symbol).description, 1.0, 1.0, speed, Requirements(power, crew))

    private fun ship(
        type: String,
        role: String,
        frame: String,
        reactor: String,
        engine: String,
        modules: String = "",
        mounts: String = "",
    ) = ShipModel(
        type,
        role,
        frames.getValue("FRAME_$frame"),
        reactors.getValue("REACTOR_$reactor"),
        engines.getValue("ENGINE_$engine"),
        modules.split(',').filter { it.isNotEmpty() }.map { this.modules.getValue("MODULE_$it") },
        mounts.split(',').filter { it.isNotEmpty() }.map { this.mounts.getValue("MOUNT_$it") },
    )
}

private val ORES =
    listOf(
        "QUARTZ_SAND",
        "SILICON_CRYSTALS",
        "PRECIOUS_STONES",
        "ICE_WATER",
        "AMMONIA_ICE",
        "IRON_ORE",
        "COPPER_ORE",
        "SILVER_ORE",
        "ALUMINUM_ORE",
        "GOLD_ORE",
        "PLATINUM_ORE",
        "DIAMONDS",
        "URANITE_ORE",
        "MERITIUM_ORE",
    )
