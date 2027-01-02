package org.rsmod.content.skills.construction.games

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.ObjectServerType
import dev.openrune.util.Wearpos
import jakarta.inject.Inject
import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.combat.commons.ranged.RangedAmmunition
import org.rsmod.api.combat.manager.PlayerAttackManager
import org.rsmod.api.config.constants
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.quiver
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.TrainingXpSource
import org.rsmod.api.player.ui.ifCloseOverlay
import org.rsmod.api.player.ui.ifOpenOverlay
import org.rsmod.api.player.ui.ifSetText
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApLoc1
import org.rsmod.api.table.construction.ConstructionRangingGameRow
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.proj.ProjAnim
import org.rsmod.game.queue.WorldQueueList
import org.rsmod.game.type.getOrNull
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class RangingGame
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val prizeChest: PrizeChest,
    private val attackManager: PlayerAttackManager,
    private val locRepo: LocRepository,
    private val worldRepo: WorldRepository,
    private val worldQueues: WorldQueueList,
    private val playerList: PlayerList,
    private val eventBus: EventBus,
) : PluginScript() {

    private class Target(val game: PrizeGame, val row: ConstructionRangingGameRow)

    private class Shooter(val uid: PlayerUid) {
        var shots = 0
        var score = 0
        val isDone
            get() = shots == MAX_SHOTS
    }

    private class Match(val session: HouseSession, val game: PrizeGame) {
        val shooters = ArrayList<Shooter>()
        val isOver
            get() = shooters.all(Shooter::isDone)

        fun isWinner(shooter: Shooter): Boolean =
            isOver && shooter.score == shooters.maxOf(Shooter::score)
    }

    private val matches = HashMap<CoordGrid, Match>()

    /** Counts up with everything shown on the board of a player. */
    private val boards = HashMap<PlayerUid, Int>()

    /** Counts up with every hit on a target, until it has its normal look back. */
    private val hits = HashMap<CoordGrid, Int>()

    override fun ScriptContext.startup() {
        val targets =
            listOf(
                Target(PrizeGame.StickAndHoop, row("dbrow.construction_ranging_game_hoop")),
                Target(PrizeGame.Darts, row("dbrow.construction_ranging_game_darts")),
                Target(PrizeGame.Archery, row("dbrow.construction_ranging_game_archery")),
            )
        for (target in targets) {
            onApLoc1(target.row.target) { shoot(target, it.loc) }
            onApLoc1(target.row.struck) { shoot(target, it.loc) }
        }
        pohInstance.addLeaveListener(::leave)
        pohInstance.addCloseListener { closed ->
            matches.values.removeAll { it.session === closed }
        }
    }

    private fun row(dbrow: String) = ConstructionRangingGameRow.getRow(dbrow)

    private suspend fun ProtectedAccess.shoot(target: Target, loc: BoundLocInfo) {
        val session = pohInstance.sessionOf(player) ?: return
        clearPendingAction()
        val hasShot = matches[loc.coords]?.shooters?.any { it.uid == player.uid && it.isDone }
        if (hasShot == true) {
            mes("You've had your ten shots. You should wait for the other players to finish.")
            return
        }
        faceLoc(loc)
        val flight = launch(target.game, loc) ?: return
        delay(flight.durations.serverDelay)
        val points = rollPoints(target.row)
        land(target, loc, points)
        val isNew = matches[loc.coords]?.shooters?.any { it.uid == player.uid } != true
        if (isNew) with(prizeChest) { offerPrize(target.game) }
        score(session, target.game, loc.coords, player, points)
    }

    private suspend fun ProtectedAccess.launch(game: PrizeGame, loc: BoundLocInfo): ProjAnim? {
        val flight =
            when (game) {
                PrizeGame.StickAndHoop -> throwHoop(loc)
                PrizeGame.Darts -> throwWeapon(loc)
                else -> shootBow(loc)
            }
        flight?.let(worldRepo::projAnim)
        return flight
    }

    private suspend fun ProtectedAccess.throwHoop(loc: BoundLocInfo): ProjAnim {
        anim("seq.human_throw_hoop1", delay = 4)
        soundArea(worldRepo, player, "synth.thrown")
        delay(1)
        anim("seq.human_throw_hoop2")
        val hoop = "spotanim.poh_hoop_projectile".asRSCM(RSCMType.SPOTANIM)
        return ProjAnim.fromPlayerToCoord(player, loc.coords, hoop, "projanim.thrown")
            .copy(startHeight = 0, endHeight = 0, startTime = 0, endTime = 30, progress = 128)
    }

    private fun ProtectedAccess.throwWeapon(loc: BoundLocInfo): ProjAnim? {
        val weapon = getOrNull(player.righthand)
        if (weapon == null || !weapon.isCategoryType("category.throwing_weapon")) {
            // UNVERIFIED: wording
            mes("You need to wield darts, throwing knives or throwing axes to play.")
            return null
        }
        val flight = weapon.takeIf { it.isStackable }?.let { flightOf(it, it, loc) }
        if (flight == null) {
            mes("You can't use that weapon here.")
            return null
        }
        playShot(weapon)
        RangedAmmunition.detractAmmo(player, Wearpos.RightHand, weapon, 1, eventBus)
        return flight
    }

    private fun ProtectedAccess.shootBow(loc: BoundLocInfo): ProjAnim? {
        val weapon = getOrNull(player.righthand)
        val charged = weapon != null && weapon.isCategoryType("category.chargebow")
        if (weapon == null || !charged && BOWS.none(weapon::isCategoryType)) {
            // UNVERIFIED: wording
            mes("You need to wield a bow or a crossbow to play.")
            return null
        }
        val quiver = getOrNull(player.quiver)
        if (!charged && !RangedAmmunition.attemptAmmoUsage(player, weapon, quiver)) return null
        val ammo = if (charged) weapon else quiver ?: return null
        val flight = flightOf(weapon, ammo, loc)
        if (flight == null) {
            mes("You can't use that weapon here.")
            return null
        }
        playShot(ammo)
        if (!charged) RangedAmmunition.detractAmmo(player, Wearpos.Quiver, ammo, 1, eventBus)
        return flight.copy(endHeight = ARCHERY_END_HEIGHT)
    }

    private fun ProtectedAccess.flightOf(
        weapon: ItemServerType,
        ammo: ItemServerType,
        loc: BoundLocInfo,
    ): ProjAnim? {
        val type = weapon.paramOrNull(params.proj_type) ?: return null
        val travel = ammo.paramOrNull(params.proj_travel) ?: return null
        return ProjAnim.fromPlayerToCoord(player, loc.coords, travel.id, type.gameval)
    }

    private fun ProtectedAccess.playShot(ammo: ItemServerType) {
        val weapon = player.righthand ?: return
        attackManager.playWeaponFx(player, CombatAttack.Ranged(weapon, type = null, style = null))
        val launch = ammo.paramOrNull(params.proj_launch)?.gameval
        spotanim(launch, height = 96, slot = constants.spotanim_slot_combat)
    }

    private fun ProtectedAccess.rollPoints(row: ConstructionRangingGameRow): Int {
        var points = 0
        for ((index, value) in row.points.withIndex()) {
            if (!statRandom("stat.ranged", row.low[index], row.high[index], 0)) break
            points = value
        }
        return points
    }

    private fun ProtectedAccess.land(target: Target, loc: BoundLocInfo, points: Int) {
        val isHoop = target.game == PrizeGame.StickAndHoop
        if (points == 0) {
            val miss = if (isHoop) "synth.poh_hoop_misses" else "synth.poh_dart_miss"
            soundArea(worldRepo, player, miss)
            return
        }
        val hit = if (isHoop) "synth.poh_stick_on_hoop" else "synth.poh_dart_land"
        soundArea(worldRepo, player, hit)
        TrainingXpSource.note(player, "construction:ranging_game")
        statAdvance("stat.ranged", target.row.xpTenths / 10.0)
        strike(loc.coords, target.row)
    }

    private fun strike(coords: CoordGrid, row: ConstructionRangingGameRow) {
        val hit = (hits[coords] ?: 0) + 1
        hits[coords] = hit
        change(coords, row, row.struck)
        worldQueues.add(STRUCK_TICKS) {
            if (hits[coords] == hit) {
                hits -= coords
                change(coords, row, row.target)
            }
        }
    }

    private fun change(
        coords: CoordGrid,
        row: ConstructionRangingGameRow,
        into: ObjectServerType,
    ) {
        val looks = listOf(row.target.id, row.struck.id)
        val standing = locRepo.findAll(coords).firstOrNull { it.id in looks } ?: return
        locRepo.change(standing, into, Int.MAX_VALUE)
    }

    private fun score(
        session: HouseSession,
        game: PrizeGame,
        coords: CoordGrid,
        player: Player,
        points: Int,
    ) {
        if (pohInstance.sessionOf(player) !== session) return
        val match = matches.getOrPut(coords) { Match(session, game) }
        val shooter =
            match.shooters.firstOrNull { it.uid == player.uid }
                ?: Shooter(player.uid).also(match.shooters::add)
        shooter.shots++
        shooter.score += points
        val lastShot = if (points == 0) "You missed" else "You scored $points"
        update(coords, match, shooter, lastShot)
    }

    private fun update(
        coords: CoordGrid,
        match: Match,
        latest: Shooter? = null,
        lastShot: String? = null,
    ) {
        if (match.isOver) {
            matches -= coords
            // UNVERIFIED: that only the first of several winners gets the prize
            val winner = match.shooters.firstOrNull(match::isWinner)?.uid?.resolve(playerList)
            winner?.let { prizeChest.award(it, match.game) }
        }
        for (shooter in match.shooters) {
            val viewer = shooter.uid.resolve(playerList) ?: continue
            showBoard(viewer, match, lastShot.takeIf { shooter === latest })
        }
    }

    private fun showBoard(player: Player, match: Match, lastShot: String?) {
        for (line in PLAYERS.indices) {
            val shooter = match.shooters.getOrNull(line)
            val name = shooter?.uid?.resolve(playerList)?.displayName
            player.ifSetText(PLAYERS[line], name.orEmpty())
            player.ifSetText(SHOTS[line], shooter?.shots?.toString().orEmpty())
            player.ifSetText(SCORES[line], shooter?.score?.toString().orEmpty())
            if (shooter == null) {
                player.ifSetText(WINNERS[line], "")
            } else if (lastShot != null) {
                player.ifSetText(LAST_SHOT, lastShot)
            }
        }
        for ((shooter, component) in match.shooters.zip(WINNERS)) {
            if (match.isWinner(shooter)) player.ifSetText(component, "Winner!")
        }
        player.ifOpenOverlay(BOARD, "component.toplevel_osrs_stretch:overlay_hud", eventBus)
        val shown = (boards[player.uid] ?: 0) + 1
        val uid = player.uid
        boards[uid] = shown
        worldQueues.add(BOARD_TICKS) {
            if (boards[uid] == shown) {
                boards -= uid
                uid.resolve(playerList)?.ifCloseOverlay(BOARD, eventBus)
            }
        }
    }

    private fun leave(player: Player) {
        if (boards.remove(player.uid) != null) player.ifCloseOverlay(BOARD, eventBus)
        for ((coords, match) in matches.toList()) {
            if (!match.shooters.removeIf { it.uid == player.uid }) continue
            if (match.shooters.isEmpty()) {
                matches -= coords
                prizeChest.endOffer(match.session, match.game)
            } else {
                update(coords, match)
            }
        }
    }

    private companion object {
        const val MAX_SHOTS = 10
        const val STRUCK_TICKS = 4
        const val BOARD_TICKS = 21
        const val ARCHERY_END_HEIGHT = 69
        const val BOARD = "interface.poh_ranging"
        const val LAST_SHOT = "component.poh_ranging:poh_ranging_lastshot"

        val BOWS = listOf("category.bow", "category.crossbow")

        val PLAYERS =
            listOf(
                "component.poh_ranging:poh_ranging_player1",
                "component.poh_ranging:poh_ranging_player2",
                "component.poh_ranging:poh_ranging_player3",
                "component.poh_ranging:poh_ranging_player4",
            )
        val SHOTS =
            listOf(
                "component.poh_ranging:poh_ranging_shots1",
                "component.poh_ranging:poh_ranging_shots2",
                "component.poh_ranging:poh_ranging_shots3",
                "component.poh_ranging:poh_ranging_shots4",
            )
        val SCORES =
            listOf(
                "component.poh_ranging:poh_ranging_score1",
                "component.poh_ranging:poh_ranging_score2",
                "component.poh_ranging:poh_ranging_score3",
                "component.poh_ranging:poh_ranging_score4",
            )
        val WINNERS =
            listOf(
                "component.poh_ranging:poh_ranging_winner1",
                "component.poh_ranging:poh_ranging_winner2",
                "component.poh_ranging:poh_ranging_winner3",
                "component.poh_ranging:poh_ranging_winner4",
            )
    }
}
