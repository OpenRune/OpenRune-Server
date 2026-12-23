package org.rsmod.content.areas.misc.fossilisland

import jakarta.inject.Inject
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting
import org.rsmod.content.skills.woodcutting.scripts.Woodcutting.Companion.axeWoodcuttingAnim
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.map.Direction
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** What grows in the Tar Swamp: vines to clear, the rubber cap mushroom and the bellshrooms. */
class TarSwamp
@Inject
constructor(private val locRepo: LocRepository, private val worldRepo: WorldRepository) :
    PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.fossil_flora_swamp_tarpit_obstacle_01_active") { rake(it.loc) }
        onOpLoc1("loc.fossil_flora_swamp_tarpit_obstacle_02_active") { chop(it.loc) }
        onOpLoc1("loc.fossil_flora_swamp_tarpit_obstacle_03_active") { chop(it.loc) }
        onOpLoc1("loc.fossil_flora_swamp_tarpit_obstacle_04_pass_active") { chop(it.loc) }

        onOpLoc1("loc.fossil_jumpshroom") { jumpOnMushroom() }
        onOpLoc1("loc.fossil_mushroom_bed_empty") { fillPit() }

        onOpLoc1(BELLSHROOM) { mesbox("Maybe its hungry...") }
        onOpLocU(BELLSHROOM, BREADCRUMBS) { feedBellshroom(it.loc, it.invSlot) }
        onOpLoc1("loc.fossil_flora_swamp_bellshroom_return") {
            swallow(it.loc, OUTER_LIP, OUTSIDE, Direction.East)
        }
    }

    private suspend fun ProtectedAccess.rake(vines: BoundLocInfo) {
        arriveDelay()
        if ("obj.rake" !in inv) {
            mes("You need a rake to do that.")
            return
        }
        clear(vines, "seq.farming_raking", "stat.farming")
    }

    private suspend fun ProtectedAccess.chop(vines: BoundLocInfo) {
        arriveDelay()
        val axe = Woodcutting.findAxe(player)
        if (axe == null) {
            mes("You need an axe to do that.")
            return
        }
        clear(vines, getInvObj(axe).axeWoodcuttingAnim.internalName, "stat.woodcutting")
    }

    private suspend fun ProtectedAccess.clear(vines: BoundLocInfo, seq: String, stat: String) {
        anim(seq)
        delay(1)
        resetAnim()
        if (locRepo.del(vines, REGROW_TICKS)) {
            statAdvance(stat, CLEAR_XP)
        }
    }

    suspend fun ProtectedAccess.jumpOnMushroom() {
        val cushioned = vars[BED] != 0
        if (!cushioned && !acceptsDamage()) {
            return
        }
        delay(1)
        telejump(ON_MUSHROOM, TeleportType.Exempt)
        delay(4)
        spotanim("spotanim.fossil_mushroom_bounce")
        anim("seq.quest_lunar_ejector_thrown")
        soundSynth("synth.moon_ejector")
        delay(4)
        telejump(ABOVE_PIT, TeleportType.Exempt)
        delay(2)
        anim("seq.quest_lunar_landing_on_face")
        soundSynth("synth.moon_fall_land")
        if (cushioned) {
            spotanim("spotanim.fossil_mushroom_bed_fade")
            vars[BED] = 0
        }
        delay(12)
        telejump(BESIDE_PIT, TeleportType.Exempt)
        if (!cushioned) {
            say("Ow!")
            takeInstantHit(HitType.Typeless, random.of(FALL_DAMAGE))
        }
    }

    private suspend fun ProtectedAccess.acceptsDamage(): Boolean {
        val accepts =
            choice2(
                "I'll take the risk of the damage.",
                true,
                "I'd better not in that case.",
                false,
                title = "That might damage you A LOT if you proceed.",
            )
        ifClose()
        return accepts
    }

    suspend fun ProtectedAccess.fillPit() {
        if (inv.count(MUSHROOM) < BED_MUSHROOMS) {
            mes("You'll need 9 Bittercap mushrooms to fill the pit.")
            return
        }
        if (invDel(inv, MUSHROOM, count = BED_MUSHROOMS).failure) {
            return
        }
        vars[BED] = 1
        vars["varbit.fossil_activity_mushroombed"] = 1
        anim("seq.farming_pick_mushroom")
        soundSynth("synth.farming_dibbing")
        objbox(MUSHROOM, "You fill the pit with Bittercap mushrooms.")
    }

    private suspend fun ProtectedAccess.feedBellshroom(bell: BoundLocInfo, slot: Int) {
        if (invDel(inv, BREADCRUMBS, count = 1, slot = slot).failure) {
            return
        }
        swallow(bell, INNER_LIP, INSIDE, Direction.South)
        say("What just happened?")
    }

    private suspend fun ProtectedAccess.swallow(
        bell: BoundLocInfo,
        lip: CoordGrid,
        exit: CoordGrid,
        facing: Direction,
    ) {
        delay(1)
        forcedWalk(lip, crossTiles = LIP_TICKS)
        delay(1)
        worldRepo.locAnim(bell, "seq.fossil_bellshroom_swallow")
        soundSynth("synth.climbing_loop", loops = 6, delay = 13)
        delay(1)
        fadeOverlay(0, 255, 0, 0, FADE_CYCLES)
        delay(1)
        telejump(exit, TeleportType.Exempt)
        faceDirection(facing)
        soundSynth("synth.squeeze_in")
        delay(1)
        fadeOverlay(0, 0, 0, 255, FADE_CYCLES)
        closeFadeOverlay(cycles = 2)
    }

    private companion object {
        const val BED = "varbit.fossil_mushroom_bed"
        const val MUSHROOM = "obj.bittercap_mushroom"
        const val BELLSHROOM = "loc.fossil_flora_swamp_bellshroom"
        const val BREADCRUMBS = "obj.hundred_pirate_breadcrumbs"

        const val BED_MUSHROOMS = 9
        const val REGROW_TICKS = 49
        const val CLEAR_XP = 2.0
        const val FADE_CYCLES = 50
        const val LIP_TICKS = 4
        val FALL_DAMAGE = 40..50

        val ON_MUSHROOM = CoordGrid(3665, 3808, 1)
        val ABOVE_PIT = CoordGrid(3687, 3756, 1)
        val BESIDE_PIT = CoordGrid(3685, 3756, 0)

        val INNER_LIP = CoordGrid(3669, 3736, 0)
        val INSIDE = CoordGrid(3656, 3750, 0)
        val OUTER_LIP = CoordGrid(3656, 3751, 0)
        val OUTSIDE = CoordGrid(3670, 3737, 0)
    }
}
