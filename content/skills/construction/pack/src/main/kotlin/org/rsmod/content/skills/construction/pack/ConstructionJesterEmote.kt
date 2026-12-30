package org.rsmod.content.skills.construction.pack

import dev.openrune.definition.dbtables.dbTable
import dev.openrune.definition.util.VarType

object ConstructionJesterEmote {
    const val ANNOUNCEMENT = 0
    const val EMOTE = 1
    const val LOOP = 2

    fun table() = dbTable("dbtable.construction_jester_emote", serverOnly = true) {
        column("announcement", ANNOUNCEMENT, VarType.STRING)
        column("emote", EMOTE, VarType.SEQ)
        column("loop", LOOP, VarType.SEQ)

        row("dbrow.construction_jester_emote_dance") {
            column(ANNOUNCEMENT, "performs a little dance")
            columnRSCM(EMOTE, "seq.emote_dance")
            columnRSCM(LOOP, "seq.emote_dance_loop")
        }

        row("dbrow.construction_jester_emote_dance_scottish") {
            column(ANNOUNCEMENT, "does a jig")
            columnRSCM(EMOTE, "seq.emote_dance_scottish")
            columnRSCM(LOOP, "seq.emote_dance_scottish_loop")
        }

        row("dbrow.construction_jester_emote_dance_spin") {
            column(ANNOUNCEMENT, "spins around")
            columnRSCM(EMOTE, "seq.emote_dance_spin")
            columnRSCM(LOOP, "seq.emote_dance_spin_loop")
        }

        row("dbrow.construction_jester_emote_dance_headbang") {
            column(ANNOUNCEMENT, "headbangs")
            columnRSCM(EMOTE, "seq.emote_dance_headbang")
            columnRSCM(LOOP, "seq.emote_dance_headbang_loop")
        }

        row("dbrow.construction_jester_emote_wave") {
            column(ANNOUNCEMENT, "waves")
            columnRSCM(EMOTE, "seq.emote_wave")
            columnRSCM(LOOP, "seq.emote_wave_loop")
        }

        row("dbrow.construction_jester_emote_cheer") {
            column(ANNOUNCEMENT, "cheers")
            columnRSCM(EMOTE, "seq.emote_cheer")
            columnRSCM(LOOP, "seq.emote_cheer_loop")
        }

        row("dbrow.construction_jester_emote_clap") {
            column(ANNOUNCEMENT, "claps")
            columnRSCM(EMOTE, "seq.emote_clap")
            columnRSCM(LOOP, "seq.emote_clap_loop")
        }

        row("dbrow.construction_jester_emote_bow") {
            column(ANNOUNCEMENT, "takes a bow")
            columnRSCM(EMOTE, "seq.emote_bow")
            columnRSCM(LOOP, "seq.emote_bow_loop")
        }

        row("dbrow.construction_jester_emote_beckon") {
            column(ANNOUNCEMENT, "beckons")
            columnRSCM(EMOTE, "seq.emote_beckon")
            columnRSCM(LOOP, "seq.emote_beckon_loop")
        }

        row("dbrow.construction_jester_emote_shrug") {
            column(ANNOUNCEMENT, "shrugs")
            columnRSCM(EMOTE, "seq.emote_shrug")
            columnRSCM(LOOP, "seq.emote_shrug_loop")
        }

        row("dbrow.construction_jester_emote_laugh") {
            column(ANNOUNCEMENT, "laughs")
            columnRSCM(EMOTE, "seq.emote_laugh")
            columnRSCM(LOOP, "seq.emote_laugh_loop")
        }

        row("dbrow.construction_jester_emote_yes") {
            column(ANNOUNCEMENT, "nods yes")
            columnRSCM(EMOTE, "seq.emote_yes")
            columnRSCM(LOOP, "seq.emote_yes_loop")
        }

        row("dbrow.construction_jester_emote_no") {
            column(ANNOUNCEMENT, "shakes his head")
            columnRSCM(EMOTE, "seq.emote_no")
            columnRSCM(LOOP, "seq.emote_no_loop")
        }

        row("dbrow.construction_jester_emote_think") {
            column(ANNOUNCEMENT, "looks thoughtful")
            columnRSCM(EMOTE, "seq.emote_think")
            columnRSCM(LOOP, "seq.emote_think_loop")
        }

        row("dbrow.construction_jester_emote_angry") {
            column(ANNOUNCEMENT, "looks angry")
            columnRSCM(EMOTE, "seq.emote_angry")
            columnRSCM(LOOP, "seq.emote_angry_loop")
        }

        row("dbrow.construction_jester_emote_cry") {
            column(ANNOUNCEMENT, "cries")
            columnRSCM(EMOTE, "seq.emote_cry")
            columnRSCM(LOOP, "seq.emote_cry_loop")
        }

        row("dbrow.construction_jester_emote_panic") {
            column(ANNOUNCEMENT, "panics")
            columnRSCM(EMOTE, "seq.emote_panic")
            columnRSCM(LOOP, "seq.emote_panic_loop")
        }

        row("dbrow.construction_jester_emote_ya_boo_sucks") {
            column(ANNOUNCEMENT, "blows a raspberry")
            columnRSCM(EMOTE, "seq.emote_ya_boo_sucks")
            columnRSCM(LOOP, "seq.emote_ya_boo_sucks_loop")
        }

        row("dbrow.construction_jester_emote_blow_kiss") {
            column(ANNOUNCEMENT, "blows a kiss")
            columnRSCM(EMOTE, "seq.emote_blow_kiss")
            columnRSCM(LOOP, "seq.emote_blow_kiss_loop")
        }

        row("dbrow.construction_jester_emote_yawn") {
            column(ANNOUNCEMENT, "yawns")
            columnRSCM(EMOTE, "seq.emote_yawn")
            columnRSCM(LOOP, "seq.emote_yawn_loop")
        }

        row("dbrow.construction_jester_emote_fremmenik_salute") {
            column(ANNOUNCEMENT, "salutes")
            columnRSCM(EMOTE, "seq.emote_fremmenik_salute")
            columnRSCM(LOOP, "seq.emote_fremmenik_salute_loop")
        }

        row("dbrow.construction_jester_emote_jump_with_joy") {
            column(ANNOUNCEMENT, "jumps for joy")
            columnRSCM(EMOTE, "seq.emote_jump_with_joy")
            columnRSCM(LOOP, "seq.emote_jump_with_joy_loop")
        }
    }
}
