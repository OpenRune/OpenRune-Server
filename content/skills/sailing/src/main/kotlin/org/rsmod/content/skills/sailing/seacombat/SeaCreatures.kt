package org.rsmod.content.skills.sailing.seacombat

/** How a sea creature attacks a boat, which picks the hull's defence bonus it rolls against. */
public enum class SeaAttackStyle {
    /** Melee of no one kind: the hull's best of stab, slash and crush. */
    Melee,
    Stab,
    Crush,
    Magic,
}

/**
 * The sea creatures that fight boats. Hitpoints, levels and animations are the cache's; max hit,
 * attack speed and style are the OSRS Wiki's (each creature's page), as is the veiled kraken's
 * `data/sea-combat.json`, which took them from live
 * captures and the Wiki, as are the death sounds. The animations are the cache's own seqs for each
 * creature. Aggression is the Wiki's: krakens and
 * every shark but the bull shark.
 */
public enum class SeaCreature(
    public val npc: String,
    public val maxHit: Int,
    public val attackSpeed: Int,
    public val style: SeaAttackStyle,
    public val heavyDefence: Int,
    public val reach: Int,
    public val impactHeight: Int,
    public val aggressive: Boolean,
    public val attackSeq: String,
    public val deathSeq: String,
    public val attackSound: String?,
    public val deathSound: String?,
    public val defendSound: String?,
    public val bountyXp: Int,
    public val armour: Int,
) {
    BullShark(
        "npc.sailing_bull_shark", maxHit = 5, attackSpeed = 4, style = SeaAttackStyle.Melee, heavyDefence = 40, reach = 1,
        impactHeight = 20, aggressive = false, attackSeq = "seq.sailing_shark_attack01", deathSeq = "seq.sailing_shark_death01", attackSound = null,
        deathSound = null, defendSound = "synth.sailing_shark_defend_01", bountyXp = 3465, armour = 0,
    ),
    HammerheadShark(
        "npc.sailing_hammerhead_shark", maxHit = 7, attackSpeed = 4, style = SeaAttackStyle.Melee, heavyDefence = 40, reach = 1,
        impactHeight = 20, aggressive = true, attackSeq = "seq.sailing_shark_attack01", deathSeq = "seq.sailing_shark_death01", attackSound = null,
        deathSound = null, defendSound = "synth.sailing_shark_defend_01", bountyXp = 8800, armour = 0,
    ),
    TigerShark(
        "npc.sailing_tiger_shark", maxHit = 9, attackSpeed = 4, style = SeaAttackStyle.Melee, heavyDefence = 40, reach = 1,
        impactHeight = 20, aggressive = true, attackSeq = "seq.sailing_shark_attack01", deathSeq = "seq.sailing_shark_death01", attackSound = null,
        deathSound = null, defendSound = "synth.sailing_shark_defend_01", bountyXp = 19910, armour = 0,
    ),
    GreatWhiteShark(
        "npc.sailing_great_white_shark", maxHit = 15, attackSpeed = 4, style = SeaAttackStyle.Melee, heavyDefence = 40, reach = 1,
        impactHeight = 20, aggressive = true, attackSeq = "seq.sailing_shark_attack01", deathSeq = "seq.sailing_shark_death01", attackSound = null,
        deathSound = null, defendSound = "synth.sailing_shark_defend_01", bountyXp = 40370, armour = 0,
    ),
    Narwhal(
        "npc.sailing_narwhal", maxHit = 7, attackSpeed = 4, style = SeaAttackStyle.Melee, heavyDefence = 40, reach = 1,
        impactHeight = 20, aggressive = false, attackSeq = "seq.sailing_monodon_attack01", deathSeq = "seq.sailing_monodon_death01", attackSound = null,
        deathSound = null, defendSound = null, bountyXp = 19910, armour = 0,
    ),
    Orca(
        "npc.sailing_orca", maxHit = 13, attackSpeed = 4, style = SeaAttackStyle.Melee, heavyDefence = 40, reach = 1,
        impactHeight = 20, aggressive = false, attackSeq = "seq.sailing_orca_attack01", deathSeq = "seq.sailing_orca_death01", attackSound = null,
        deathSound = null, defendSound = null, bountyXp = 47080, armour = 0,
    ),
    PygmyKraken(
        "npc.sailing_pygmy_kraken", maxHit = 10, attackSpeed = 5, style = SeaAttackStyle.Magic, heavyDefence = 60, reach = 6,
        impactHeight = 20, aggressive = true, attackSeq = "seq.npc_kraken01_magic01", deathSeq = "seq.npc_kraken01_death01", attackSound = "synth.pygmy_kraken_attack_02",
        deathSound = null, defendSound = null, bountyXp = 14575, armour = 0,
    ),
    SpinedKraken(
        "npc.sailing_spined_kraken", maxHit = 14, attackSpeed = 5, style = SeaAttackStyle.Magic, heavyDefence = 60, reach = 6,
        impactHeight = 20, aggressive = true, attackSeq = "seq.npc_kraken01_magic01", deathSeq = "seq.npc_kraken01_death01", attackSound = "synth.pygmy_kraken_attack_02",
        deathSound = null, defendSound = null, bountyXp = 30965, armour = 0,
    ),
    ArmouredKraken(
        "npc.sailing_armoured_kraken", maxHit = 18, attackSpeed = 5, style = SeaAttackStyle.Magic, heavyDefence = 125, reach = 6,
        impactHeight = 20, aggressive = true, attackSeq = "seq.npc_kraken01_magic01", deathSeq = "seq.npc_kraken01_death01", attackSound = "synth.pygmy_kraken_attack_02",
        deathSound = null, defendSound = null, bountyXp = 40370, armour = 0,
    ),
    VampyreKraken(
        "npc.sailing_vampyre_kraken", maxHit = 22, attackSpeed = 5, style = SeaAttackStyle.Magic, heavyDefence = 60, reach = 6,
        impactHeight = 20, aggressive = true, attackSeq = "seq.npc_kraken01_magic01", deathSeq = "seq.npc_kraken01_death01", attackSound = "synth.pygmy_kraken_attack_02",
        deathSound = null, defendSound = null, bountyXp = 47080, armour = 0,
    ),
    VeiledKraken(
        "npc.sailing_veiled_kraken", maxHit = 19, attackSpeed = 5, style = SeaAttackStyle.Crush, heavyDefence = 0, reach = 6,
        impactHeight = 20, aggressive = true, attackSeq = "seq.npc_kraken01_melee01", deathSeq = "seq.npc_kraken01_death01", attackSound = null,
        deathSound = null, defendSound = null, bountyXp = 47080, armour = 15,
    ),
    EagleRay(
        "npc.sailing_eagle_ray", maxHit = 3, attackSpeed = 4, style = SeaAttackStyle.Melee, heavyDefence = 20, reach = 1,
        impactHeight = 20, aggressive = false, attackSeq = "seq.npc_eagleray01_attack01", deathSeq = "seq.npc_eagleray01_death01", attackSound = "synth.ray_attack_02",
        deathSound = "synth.ray_death_01", defendSound = null, bountyXp = 3465, armour = 0,
    ),
    ButterflyRay(
        "npc.sailing_butterfly_ray", maxHit = 4, attackSpeed = 4, style = SeaAttackStyle.Melee, heavyDefence = 20, reach = 1,
        impactHeight = 20, aggressive = false, attackSeq = "seq.npc_butterflyray01_attack01", deathSeq = "seq.npc_butterflyray01_death01", attackSound = "synth.ray_attack_02",
        deathSound = "synth.ray_death_01", defendSound = null, bountyXp = 8800, armour = 0,
    ),
    Stingray(
        "npc.sailing_stingray", maxHit = 6, attackSpeed = 4, style = SeaAttackStyle.Melee, heavyDefence = 20, reach = 1,
        impactHeight = 20, aggressive = false, attackSeq = "seq.npc_stingray01_attack01", deathSeq = "seq.npc_stingray01_death01", attackSound = "synth.ray_attack_02",
        deathSound = "synth.ray_death_01", defendSound = null, bountyXp = 11825, armour = 0,
    ),
    MantaRay(
        "npc.sailing_manta_ray", maxHit = 8, attackSpeed = 4, style = SeaAttackStyle.Melee, heavyDefence = 20, reach = 1,
        impactHeight = 20, aggressive = false, attackSeq = "seq.npc_mantaray01_attack01", deathSeq = "seq.npc_mantaray01_death01", attackSound = "synth.ray_attack_02",
        deathSound = "synth.ray_death_01", defendSound = null, bountyXp = 25135, armour = 0,
    ),
    Osprey(
        "npc.sailing_osprey", maxHit = 6, attackSpeed = 4, style = SeaAttackStyle.Stab, heavyDefence = 10, reach = 4,
        impactHeight = 210, aggressive = false, attackSeq = "seq.npc_osprey_flying_attack_01", deathSeq = "seq.npc_osprey_flying_death_01", attackSound = "synth.osprey_attack_01",
        deathSound = "synth.osprey_death_01", defendSound = null, bountyXp = 3465, armour = 0,
    ),
    Albatross(
        "npc.sailing_albatross", maxHit = 10, attackSpeed = 4, style = SeaAttackStyle.Stab, heavyDefence = 10, reach = 4,
        impactHeight = 210, aggressive = false, attackSeq = "seq.npc_albatross_flying_attack_01", deathSeq = "seq.npc_albatross_flying_death_01", attackSound = null,
        deathSound = null, defendSound = null, bountyXp = 14575, armour = 0,
    ),
    Frigatebird(
        "npc.sailing_frigatebird", maxHit = 8, attackSpeed = 4, style = SeaAttackStyle.Stab, heavyDefence = 10, reach = 4,
        impactHeight = 210, aggressive = false, attackSeq = "seq.npc_frigatebird_flying_attack_01", deathSeq = "seq.npc_frigatebird_flying_death_01", attackSound = "synth.frigate_attack_01",
        deathSound = null, defendSound = null, bountyXp = 11825, armour = 0,
    ),
    Tern(
        "npc.sailing_tern", maxHit = 3, attackSpeed = 4, style = SeaAttackStyle.Stab, heavyDefence = 10, reach = 4,
        impactHeight = 264, aggressive = false, attackSeq = "seq.npc_tern_flying_attack_01", deathSeq = "seq.npc_tern_flying_death_01", attackSound = "synth.tern_attack_01",
        deathSound = "synth.tern_death_01", defendSound = null, bountyXp = 3465, armour = 0,
    ),
    Mogre(
        "npc.sailing_sea_mogre", maxHit = 6, attackSpeed = 6, style = SeaAttackStyle.Crush, heavyDefence = 0, reach = 1,
        impactHeight = 20, aggressive = false, attackSeq = "seq.npc_sea_mogre_attack_melee01", deathSeq = "seq.npc_sea_mogre_death_float", attackSound = "synth.sailing_mogre_melee_attack_01",
        deathSound = "synth.sailing_mogre_death_float_01", defendSound = "synth.sailing_mogre_defend_02", bountyXp = 3465, armour = 0,
    ),
    MogreF(
        "npc.sailing_sea_mogre_f", maxHit = 6, attackSpeed = 6, style = SeaAttackStyle.Crush, heavyDefence = 0, reach = 1,
        impactHeight = 20, aggressive = false, attackSeq = "seq.npc_sea_mogre_attack_melee01", deathSeq = "seq.npc_sea_mogre_death_float", attackSound = "synth.sailing_mogre_melee_attack_01",
        deathSound = "synth.sailing_mogre_death_float_01", defendSound = "synth.sailing_mogre_defend_02", bountyXp = 3465, armour = 0,
    ),
    Dolphin(
        "npc.sailing_dolphin", maxHit = 2, attackSpeed = 4, style = SeaAttackStyle.Crush, heavyDefence = 0, reach = 1,
        impactHeight = 20, aggressive = false, attackSeq = "seq.sailing_dolphin_attack01", deathSeq = "seq.sailing_dolphin_death01", attackSound = "synth.dolphin_attack_01",
        deathSound = null, defendSound = null, bountyXp = 0, armour = 0,
    );

    public val npcName: String
        get() = npc

    /** The corpse it leaves, whose Harvest gives its loot (the female sea mogre leaves the mogre's). */
    public val deadName: String
        get() = if (this == MogreF) "npc.sailing_sea_mogre_dead" else DEAD_NPCS.getValue(npc)

    public companion object {
        private val byName = entries.associateBy { it.npc }

        public fun of(name: String): SeaCreature? = byName[name] ?: byName["npc." + name]
    }
}

/**
 * The cannonballs a boat's cannon fires, by the `sailing_combat_preferred_ammunition` type: their
 * `data/sea-combat.json` lists them.
 */
public enum class Cannonball(
    public val type: Int,
    public val obj: String,
    public val displayName: String,
    public val accuracy: Int,
    public val strength: Int,
    public val travel: String,
) {
    Bronze(1, "obj.bronze_cannonball", "bronze cannonball", 12, 43, "spotanim.sailing_cannonball_travel_bronze"),
    Iron(2, "obj.iron_cannonball", "iron cannonball", 16, 56, "spotanim.sailing_cannonball_travel_iron"),
    Steel(3, "obj.mcannonball", "steel cannonball", 20, 74, "spotanim.sailing_cannonball_travel_steel"),
    Mithril(4, "obj.mithril_cannonball", "mithril cannonball", 30, 105, "spotanim.sailing_cannonball_travel_mithril"),
    Granite(5, "obj.granite_cannonball", "granite cannonball", 30, 125, "spotanim.sailing_cannonball_travel_granite"),
    Adamant(6, "obj.adamant_cannonball", "adamant cannonball", 50, 157, "spotanim.sailing_cannonball_travel_adamant"),
    Rune(7, "obj.rune_cannonball", "rune cannonball", 64, 201, "spotanim.sailing_cannonball_travel_rune"),
    Dragon(8, "obj.dragon_cannonball", "dragon cannonball", 80, 270, "spotanim.sailing_cannonball_travel_dragon");

    public val projectile: String
        get() = travel

    public companion object {
        public fun ofType(type: Int): Cannonball? = entries.firstOrNull { it.type == type }

        public fun ofObj(obj: String): Cannonball? = entries.firstOrNull { it.obj == obj }
    }
}

private val DEAD_NPCS: Map<String, String> =
    mapOf(
        "npc.sailing_albatross" to "npc.sailing_albatross_dead",
        "npc.sailing_armoured_kraken" to "npc.sailing_armoured_kraken_dead",
        "npc.sailing_bull_shark" to "npc.sailing_bull_shark_dead",
        "npc.sailing_butterfly_ray" to "npc.sailing_butterfly_ray_dead",
        "npc.sailing_dolphin" to "npc.sailing_dolphin_dead",
        "npc.sailing_eagle_ray" to "npc.sailing_eagle_ray_dead",
        "npc.sailing_frigatebird" to "npc.sailing_frigatebird_dead",
        "npc.sailing_great_white_shark" to "npc.sailing_great_white_shark_dead",
        "npc.sailing_hammerhead_shark" to "npc.sailing_hammerhead_shark_dead",
        "npc.sailing_manta_ray" to "npc.sailing_manta_ray_dead",
        "npc.sailing_narwhal" to "npc.sailing_narwhal_dead",
        "npc.sailing_orca" to "npc.sailing_orca_dead",
        "npc.sailing_osprey" to "npc.sailing_osprey_dead",
        "npc.sailing_pygmy_kraken" to "npc.sailing_pygmy_kraken_dead",
        "npc.sailing_sea_mogre" to "npc.sailing_sea_mogre_dead",
        "npc.sailing_spined_kraken" to "npc.sailing_spined_kraken_dead",
        "npc.sailing_stingray" to "npc.sailing_stingray_dead",
        "npc.sailing_tern" to "npc.sailing_tern_dead",
        "npc.sailing_tiger_shark" to "npc.sailing_tiger_shark_dead",
        "npc.sailing_vampyre_kraken" to "npc.sailing_vampyre_kraken_dead",
        "npc.sailing_veiled_kraken" to "npc.sailing_veiled_kraken_dead",
    )
