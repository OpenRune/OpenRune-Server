package org.rsmod.content.minigames.gotr.quest

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.registry.region.RegionRegistry
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.table.GotrCellRow
import org.rsmod.api.table.GotrPortalRow
import org.rsmod.content.minigames.gotr.RiftItems
import org.rsmod.content.minigames.gotr.RiftMap
import org.rsmod.content.minigames.gotr.RiftTravel
import org.rsmod.content.minigames.gotr.feedingGesture
import org.rsmod.content.minigames.gotr.shapeGuardian
import org.rsmod.content.quest.area.misthalin.SceneRegion
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * The player's first defence of the temple, which goes by the apprentices' instructions instead of
 * the clock. The minigame's scripts ask [isRunning] and leave the player's actions to this one.
 */
class TempleLesson
@Inject
constructor(
    private val eye: TempleOfTheEye,
    private val lessons: LessonTemples,
    private val talks: LessonTalks,
    private val scenes: RiftScenes,
    private val tower: TowerTalks,
    private val regions: EyeRegions,
    private val registry: RegionRegistry,
    private val travel: RiftTravel,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpNpc1("npc.tote_great_guardian") { powerUp() }
        for (portal in LessonPortal.entries) {
            onOpLoc1(portal.active) { enterPortal(portal) }
        }
        onOpLocU(LessonPortal.WATER.dormant, LessonTalks.TALISMAN) { useTalisman() }
    }

    internal fun isRunning(player: Player): Boolean =
        RegionRegistry.inWorkingArea(player.coords) && eye.stage(player) == EyeStage.RIFT_OPEN

    /** Takes the player back to the besieged temple after having left it early. */
    internal suspend fun enter(access: ProtectedAccess, travel: suspend (CoordGrid) -> Unit) =
        regions.withCopies(access, EyeMap.BESIEGED_TEMPLE) { copies ->
            val copy = copies.single()
            lessons.open(copy, access.player)
            travel(SceneRegion(copy)[EyeMap.BESIEGED_TEMPLE_ENTRANCE])
        }

    /** The altar around the player, who is in a private copy of it. */
    internal fun altarPortal(player: Player): GotrPortalRow? =
        if (!isRunning(player)) null
        else RiftMap.altarPortal(registry.normalizeCoords(player.coords))

    /**
     * UNVERIFIED: the first visit was recorded with a talisman and the second without one. That the
     * player keeps finding one until Tamara has seen it only makes sure that there is one.
     */
    internal fun findsTalisman(player: Player, portal: GotrPortalRow): Boolean =
        portal.talismanGameval == LessonTalks.TALISMAN &&
            player.lessonStep in LessonStep.VISIT_WATER_ALTAR..LessonStep.SHOW_TALISMAN &&
            player.inv.count(LessonTalks.TALISMAN) == 0

    internal fun allowsMining(player: Player): Boolean =
        isRunning(player) && player.lessonStep >= LessonStep.MAKE_ESSENCE

    /** Whether the player has mined enough and says so instead of going on. */
    internal suspend fun stopMining(access: ProtectedAccess): Boolean =
        with(access) {
            if (!isRunning(player) || inv.count(RiftItems.FRAGMENT) < ENOUGH_FRAGMENTS) return false
            resetAnim()
            startDialogue {
                if (player.learntWorkbench) {
                    chatPlayer(neutral, "I think I have enough fragments for now.")
                } else {
                    chatPlayer(
                        neutral,
                        "I think I have enough fragments. I should speak to Felix about what " +
                            "to do with them.",
                    )
                }
            }
            return true
        }

    internal suspend fun placeCell(access: ProtectedAccess) =
        with(access) {
            val temple = lessons.of(player) ?: return
            val cell = RiftItems.chargedCell(player)
            if (cell == null) {
                mes("Nothing interesting happens.")
                return
            }
            when (player.lessonStep) {
                LessonStep.PLACE_CELL -> {
                    if (!insert(cell, "synth.gotr_place_battery_03")) return
                    temple.buildBarrier()
                    player.lessonStep = LessonStep.BARRIER_BUILT
                    delay(1)
                    with(talks) { marvelAtBarrier() }
                }
                LessonStep.RECHARGE_BARRIER -> {
                    if (!insert(cell, "synth.gotr_place_battery_07")) return
                    temple.rechargeBarrier(cell)
                    mes("${consumed(cell)} <col=ff0000>recharges</col> the barrier.")
                    player.lessonStep = LessonStep.FEED_GUARDIAN
                }
                LessonStep.USE_TALISMAN -> {
                    if (cell.tier < LessonTemple.mediumCell.tier) {
                        mes(NO_NEED)
                        return
                    }
                    if (!insert(cell, "synth.gotr_place_battery_13")) return
                    temple.strengthenBarrier(LessonTemple.mediumCell)
                    mes("${consumed(cell)} <col=ff0000>strengthens</col> the barrier.")
                    player.lessonStep = LessonStep.BARRIER_STRENGTHENED
                    delay(1)
                    with(talks) { marvelAtStrongBarrier() }
                }
                else -> mes(NO_NEED)
            }
        }

    private fun ProtectedAccess.insert(cell: GotrCellRow, synth: String): Boolean {
        if (invDel(inv, cell.cellGameval, 1).failure) return false
        anim("seq.human_pickupfloor")
        soundSynth(synth)
        return true
    }

    private fun consumed(cell: GotrCellRow): String =
        "The ${cell.cell.name.lowercase()} is consumed as it"

    internal suspend fun assemble(access: ProtectedAccess, isCatalytic: Boolean) =
        with(access) {
            val step = player.lessonStep
            val isMade = if (isCatalytic) player.madeMindGuardian else player.madeAirGuardian
            val isWanted =
                step == LessonStep.MAKE_GUARDIANS && !isMade ||
                    step == LessonStep.MAKE_STRONG_GUARDIAN
            if (!isWanted) {
                mes(NO_NEED)
                return
            }
            if (cellFor(step) == null) {
                mesbox(
                    "You will need a charged cell to power any rift guardians you create from " +
                        "this essence pile."
                )
                return
            }
            if ("obj.chisel" !in inv) {
                mes("Nothing interesting happens.")
                return
            }
            shapeGuardian()
            val cell = cellFor(step) ?: return
            val temple = lessons.of(player) ?: return
            temple.raiseGuardian(cell, isCatalytic)
            delay(1)
            if (invDel(inv, cell.cellGameval, 1).failure) return
            mes(
                "The powers of the ${cell.cell.name.lowercase()} extend into the essence. A " +
                    "Guardian comes to life."
            )
            soundSynth("synth.poh_marbles")
            delay(GUARDIAN_TICKS)
            admire(step, isCatalytic)
        }

    /** The strong guardian takes a medium cell, or it would not be any stronger than the others. */
    private fun ProtectedAccess.cellFor(step: Int): GotrCellRow? =
        RiftItems.chargedCell(player)?.takeIf {
            step == LessonStep.MAKE_GUARDIANS || it.tier >= LessonTemple.mediumCell.tier
        }

    private suspend fun ProtectedAccess.admire(step: Int, isCatalytic: Boolean) {
        if (step == LessonStep.MAKE_STRONG_GUARDIAN) {
            player.isStrongGuardianCatalytic = isCatalytic
            player.lessonStep = LessonStep.STRONG_GUARDIAN_MADE
            with(talks) { admireStrongGuardian() }
            return
        }
        if (isCatalytic) player.madeMindGuardian = true else player.madeAirGuardian = true
        val isSecond = player.madeMindGuardian && player.madeAirGuardian
        if (isSecond) player.lessonStep = LessonStep.GUARDIANS_MADE
        with(talks) { admireGuardian(isCatalytic, isSecond) }
    }

    private suspend fun ProtectedAccess.enterPortal(portal: LessonPortal) {
        arriveDelay()
        travelToAltar(portal)
    }

    private suspend fun ProtectedAccess.useTalisman() {
        arriveDelay()
        if (player.lessonStep < LessonStep.USE_TALISMAN) return
        if (invDel(inv, LessonTalks.TALISMAN, 1).failure) return
        travelToAltar(LessonPortal.WATER)
    }

    private suspend fun ProtectedAccess.travelToAltar(portal: LessonPortal) {
        val template = if (portal == LessonPortal.MIND) EyeMap.MIND_ALTAR else EyeMap.WATER_ALTAR
        regions.withCopies(this, template) { copies ->
            travel.toAltar(this, portal.table, SceneRegion(copies.single())[portal.landing])
        }
    }

    /** Leads out of an altar into a new copy of the temple. */
    internal suspend fun returnFromAltar(access: ProtectedAccess, portal: GotrPortalRow) {
        val lessonPortal = LessonPortal.entries.first { it.table.rowId == portal.rowId }
        regions.withCopies(access, EyeMap.BESIEGED_TEMPLE) { copies ->
            val copy = copies.single()
            lessons.open(copy, access.player)
            travel.toTemple(access, portal, SceneRegion(copy)[lessonPortal.wayBack])
        }
    }

    private suspend fun ProtectedAccess.powerUp() {
        val step = player.lessonStep
        if (RiftItems.stones.none { inv.count(it) > 0 }) {
            startDialogue {
                greatGuardian(neutral, "My power level is too low. Bring me guardian stones.")
            }
            return
        }
        when (step) {
            in 0..LessonStep.RECHARGE_BARRIER -> with(talks) { barrierComesFirst() }
            LessonStep.GUARDIAN_FED -> with(talks) { needMorePower() }
            LessonStep.USE_TALISMAN -> startDialogue { with(talks) { tamara() } }
            LessonStep.BARRIER_STRENGTHENED -> with(talks) { marvelAtStrongBarrier() }
            LessonStep.FEED_GUARDIAN -> {
                feed(FIRST_STONES_XP, LessonStep.GUARDIAN_FED)
                with(talks) { needMorePower() }
            }
            LessonStep.VISIT_WATER_ALTAR -> {
                feed(FIRST_STONES_XP, LessonStep.SHOW_TALISMAN)
                with(talks) { needEvenMorePower() }
            }
            LessonStep.CLOSE_RIFT -> {
                feed(LAST_STONES_XP, LessonStep.DONE)
                closeRift(this)
            }
            else -> startDialogue { with(talks) { tamara() } }
        }
    }

    /**
     * UNVERIFIED: only feedings of five stones were recorded, so that their number does not matter
     * is a guess.
     */
    private suspend fun ProtectedAccess.feed(xp: Double, nextStep: Int) {
        feedingGesture()
        delay(1)
        for (stone in RiftItems.stones) {
            val held = inv.count(stone)
            if (held > 0) invDel(inv, stone, held)
        }
        statAdvance("stat.runecrafting", xp)
        player.lessonStep = nextStep
        if (nextStep == LessonStep.DONE) eye.reach(this, EyeStage.GUARDIAN_CHARGED)
    }

    /** The closing scene and what follows it in the basement of the Wizards' Tower. */
    internal suspend fun closeRift(access: ProtectedAccess) {
        if (!scenes.closeRift(access)) return
        access.delay(REPORT_TICKS)
        tower.reportTo(access)
    }

    internal suspend fun begin(access: ProtectedAccess) {
        if (!isRunning(access.player)) return
        access.delay(OPENING_TICKS)
        with(talks) { access.wonderAboutCells() }
    }

    internal companion object {
        const val RUNE_XP_FACTOR = 8.0

        private const val NO_NEED = "There's no need to do that right now."
        private const val ENOUGH_FRAGMENTS = 5
        private const val GUARDIAN_TICKS = 4
        private const val OPENING_TICKS = 1
        private const val REPORT_TICKS = 2
        private const val FIRST_STONES_XP = 750.0
        private const val LAST_STONES_XP = 1650.0
    }
}
