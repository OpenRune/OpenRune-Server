package org.rsmod.content.minigames.roguesden.pack

import dev.openrune.definition.dbtables.DBTable
import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

/** What the traps and obstacles look and sound like, and what it takes to get past them. */
object RoguesDenHazardTables {
    const val TRAP_LOC = 0
    const val TRAP_PLAYER_SEQ = 1
    const val TRAP_LOC_SEQ = 2
    const val TRAP_SYNTHS = 3

    const val SWEEPER_LOC = 0
    const val SWEEPER_AGILITY = 1
    const val SWEEPER_SYNTH = 2
    const val SWEEPER_SWING_SEQ = 3

    /**
     * UNVERIFIED: the recordings only cover floor spikes and the three wall traps. How the others
     * look and sound is taken from the names of the animations and sounds.
     */
    fun traps(): DBTable =
        dbTable("dbtable.roguesden_trap", serverOnly = true) {
            column("loc", TRAP_LOC, VarType.LOC)
            column("player_seq", TRAP_PLAYER_SEQ, VarType.SEQ)
            column("loc_seq", TRAP_LOC_SEQ, VarType.SEQ)
            column("synths", TRAP_SYNTHS, VarType.STRING)

            fun trap(
                row: String,
                loc: String,
                playerSeq: String,
                locSeq: String,
                vararg synths: String,
            ) =
                row(row) {
                    columnRSCM(TRAP_LOC, loc)
                    columnRSCM(TRAP_PLAYER_SEQ, playerSeq)
                    columnRSCM(TRAP_LOC_SEQ, locSeq)
                    column(TRAP_SYNTHS, *synths)
                }

            trap(
                "dbrow.roguesden_trap_floor_spikes",
                "loc.roguesden_trap_floor_spikes",
                playerSeq = "seq.agilityarena_player_spiked",
                locSeq = "seq.agilityarena_floorspikes_activate",
                "synth.floor_spikes",
            )
            trap(
                "dbrow.roguesden_trap_spring_tile",
                "loc.roguesden_trap_floor_springtile",
                playerSeq = "seq.rogue_springy_death",
                locSeq = "seq.roguesden_spring_trap",
                "synth.spring_floor",
            )
            trap(
                "dbrow.roguesden_trap_explosion",
                "loc.roguesden_trap_floor_explosion",
                playerSeq = "seq.roguesden_player_explosion",
                locSeq = "seq.rogue_explosion",
                "synth.explosion",
            )
            trap(
                "dbrow.roguesden_trap_wall_spikes",
                "loc.roguesden_trap_wall_spikes",
                playerSeq = "seq.agilityarena_player_spiked",
                locSeq = "seq.rogue_wall_spikes",
                "synth.floor_spikes",
            )
            trap(
                "dbrow.roguesden_trap_poison_gas",
                "loc.roguesden_trap_wall_poison_gas",
                playerSeq = "seq.roguesden_player_poison_choke",
                locSeq = "seq.rogue_poison_gas",
                "synth.steam_mid",
            )
            trap(
                "dbrow.roguesden_trap_crusher",
                "loc.roguesden_trap_wall_crusher",
                playerSeq = "seq.human_mm_flyback",
                locSeq = "seq.rogue_wall_crush",
                "synth.wall_crusher",
                "synth.wall_crushed",
            )
            trap(
                "dbrow.roguesden_trap_spinning_blades",
                "loc.roguesden_trap_floor_scytheblade",
                playerSeq = "seq.human_mm_flyback",
                locSeq = "seq.rogue_scytheblades_twist",
                "synth.rogue_spinblades_2",
            )
        }

    /**
     * UNVERIFIED: the wiki only covers how much Agility the wall scythe takes. The rest of it follows
     * the timed blade.
     */
    fun sweepers(): DBTable =
        dbTable("dbtable.roguesden_sweeper", serverOnly = true) {
            column("loc", SWEEPER_LOC, VarType.LOC)
            column("agility", SWEEPER_AGILITY, VarType.INT)
            column("synth", SWEEPER_SYNTH, VarType.STRING)
            column("swing_seq", SWEEPER_SWING_SEQ, VarType.SEQ)

            fun sweeper(
                row: String,
                loc: String,
                agility: Int,
                synth: String,
                swingSeq: String? = null,
            ) =
                row(row) {
                    columnRSCM(SWEEPER_LOC, loc)
                    column(SWEEPER_AGILITY, agility)
                    column(SWEEPER_SYNTH, synth)
                    if (swingSeq != null) columnRSCM(SWEEPER_SWING_SEQ, swingSeq)
                }

            sweeper(
                "dbrow.roguesden_sweeper_pendulum",
                "loc.roguesden_trap_floor_pendulum",
                agility = 3,
                synth = "synth.player_dive",
            )
            sweeper(
                "dbrow.roguesden_sweeper_timed_blade",
                "loc.roguesden_trap_floor_timedblade",
                agility = 3,
                synth = "synth.rogue_timedblades_avoid",
                swingSeq = "seq.agilityarena_timedblades_spin2",
            )
            sweeper(
                "dbrow.roguesden_sweeper_wall_scythe",
                "loc.roguesden_trap_wall_scytheblade",
                agility = 10,
                synth = "synth.rogue_scythe_avoid",
                swingSeq = "seq.rogue_wall_scythe",
            )
            sweeper(
                "dbrow.roguesden_sweeper_wall_saw",
                "loc.roguesden_trap_wall_saw",
                agility = 3,
                synth = "synth.rogue_timedblades_avoid",
                swingSeq = "seq.rogue_wall_saw",
            )
        }
}
