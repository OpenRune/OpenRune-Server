package org.rsmod.content.skills.sailing.crew

import kotlin.random.Random

/** What a crewmate is doing when they say something over their head at sea. */
public enum class CrewLine {
    Idle,
    Helm,
    Trim,
    Hook,
    Salvaged,
    HoldFull,
    ShipTooComplicated,
    HookTooComplicated,
    HazardousWaters,
    NoRepairKits,
    Repaired,
    NoAmmo,
    IdleAtCannon,
    CantAttack,
    WindMote,
    WindCatcherOn,
    WindCatcherOff,
    GaleCatcherOn,
    GaleCatcherOff,
}

/**
 * The crewmates' overhead lines at sea, from their OSRS Wiki transcripts (the lines shown over
 * A crewmate whose transcript has no line for a moment says nothing then.
 */
public object CrewLines {
    private const val TRIMMED = "Trimmed those sails good and proper, Captain!"
    private const val SALVAGED = "Managed to hook some salvage! I'll put it in the cargo hold."
    private const val HOLD_FULL = "The cargo hold is full. I can't salvage anything."
    private const val NO_KITS = "I can't find any repair kits in the cargo hold."
    private const val REPAIRED = "Aye, that's better."
    private const val NO_AMMO = "I can't find any ammo in the cargo hold."
    private const val MOTE = "I've caught a wind mote!"

    private val byKey: Map<String, Map<CrewLine, List<String>>> =
        mapOf(
            "generic_1" to
                mapOf(
                    CrewLine.Idle to
                        listOf(
                            "C for miles. C for fish.",
                            "I'm a bit taters in this wind.",
                            "Wish I had a boat.",
                            "Been on me pins all day i 'ave.",
                        ),
                    CrewLine.Helm to listOf("I've half-inched the 'elm and me mince pies are on the sails."),
                    CrewLine.Trim to listOf(TRIMMED),
                    CrewLine.Hook to listOf("'avin a butchers at the hook."),
                    CrewLine.Salvaged to listOf(SALVAGED),
                    CrewLine.HoldFull to listOf(HOLD_FULL),
                    CrewLine.ShipTooComplicated to listOf("Afraid that ship is a bit too complicated for me to salvage."),
                    CrewLine.HookTooComplicated to listOf("This salvaging hook is a bit too complicated for me."),
                    CrewLine.HazardousWaters to
                        listOf("It's not safe to salvage shipwrecks that are in hazardous waters."),
                    CrewLine.NoRepairKits to listOf(NO_KITS),
                    CrewLine.Repaired to listOf(REPAIRED),
                    CrewLine.NoAmmo to listOf(NO_AMMO),
                    CrewLine.WindMote to listOf(MOTE),
                    CrewLine.WindCatcherOn to listOf("Enabling the wind catcher!"),
                    CrewLine.WindCatcherOff to listOf("Disabling the wind catcher!"),
                    CrewLine.GaleCatcherOn to listOf("Enabling the gale catcher!"),
                    CrewLine.GaleCatcherOff to listOf("Disabling the gale catcher!"),
                ),
            "fremennik" to
                mapOf(
                    CrewLine.Idle to
                        listOf(
                            "Sometimes I even impress myself.",
                            "Let me know when we reach the Sharhai.",
                            "You don't want me doing anything so I don't show up the rest of the crew, right?",
                            "I was born for this.",
                        )
                ),
            "spirit_angler" to
                mapOf(
                    CrewLine.Helm to
                        listOf(
                            "These sails are blocking my view.",
                            "I can't focus on being the lookout with all this work to do.",
                        )
                ),
            "captain_siad" to
                mapOf(
                    CrewLine.Idle to
                        listOf(
                            "This really is my passion.",
                            "Life is easier on the sea.",
                            "This is so much better than being cooped up in that camp.",
                            "I'm just happy to be here.",
                        ),
                    CrewLine.Helm to listOf("This reminds me of my last holiday.", "All looking good on the sails."),
                    CrewLine.Trim to listOf(TRIMMED),
                    CrewLine.Hook to listOf("One man's rubbish..."),
                    CrewLine.Salvaged to listOf(SALVAGED),
                    CrewLine.HoldFull to listOf(HOLD_FULL),
                    CrewLine.NoRepairKits to listOf(NO_KITS),
                    CrewLine.Repaired to listOf(REPAIRED),
                    CrewLine.NoAmmo to listOf(NO_AMMO),
                    CrewLine.IdleAtCannon to listOf("Sailing was supposed to be peaceful."),
                    CrewLine.CantAttack to listOf("I can't attack your target, Captain."),
                    CrewLine.WindMote to listOf(MOTE),
                    CrewLine.WindCatcherOn to listOf("Enabling the wind catcher!"),
                    CrewLine.WindCatcherOff to listOf("Disabling the wind catcher!"),
                ),
            "ghost_jenkins" to
                mapOf(
                    CrewLine.Idle to
                        listOf(
                            "Woooo wooo.",
                            "Woooo wooo wooo.",
                            "Woooo wooo!",
                            "Wooo wooo wooooo.",
                            "Wooo!",
                            "Woooo wooo wooooo.",
                            "Woooo wooooo woooo.",
                            "Wooo.",
                            "Woooo wooo wooo!",
                            "Wooo! Wooo  woo!",
                            "Woooo wooo wooooo woooo.",
                            "Wooo! Wooo! Wooo!",
                        )
                ),
        )

    /** The lines [crew] has for [line], none when their transcript gives none. */
    public fun of(crew: Crewmate, line: CrewLine): List<String> = byKey[crew.key]?.get(line).orEmpty()

    /** One of [crew]'s lines for [line], or null. */
    public fun pick(crew: Crewmate, line: CrewLine, random: Random = Random): String? =
        of(crew, line).takeIf { it.isNotEmpty() }?.let { it[random.nextInt(it.size)] }
}
