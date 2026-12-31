package org.rsmod.content.bosses.vardorvis

import jakarta.inject.Inject
import org.rsmod.api.instances.BossInstanceRegistry
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceEnterTransition
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceScript
import org.rsmod.api.instances.withInstanceEnterTransition
import org.rsmod.api.instances.withInstanceLeaveTransition
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarBit
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLoc5
import org.rsmod.api.script.onPlayerInit
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.ScriptContext

class VardorvisInstance @Inject constructor(registry: BossInstanceRegistry) :
    InstanceScript(registry) {

    private var Player.stranglewoodProgress by intVarBit(STRANGLEWOOD_VARBIT)

    private val pendingAwakened = HashSet<Player>()

    override fun settingsRow(): String = "dbrow.instance_vardorvis"

    override fun area(): InstanceArea = INSTANCE

    // Every visit is a new fight, which can take another orb.
    override fun destroyWhenEmpty(): Boolean = true

    override fun ScriptContext.configure() {
        onEnterPrelude { result, enter ->
            if (result is InstanceManager.Result.Created && pendingAwakened.remove(player)) {
                val boss = manager.npcsForInstance(result.session.id).firstOrNull()
                if (boss != null && invDel(inv, AWAKENERS_ORB, 1).success) {
                    markAwakened(boss)
                    result.session.bestTimeKey = AWAKENED_TIME_KEY
                }
            }
            withInstanceEnterTransition(InstanceEnterTransition(message = ENTER_MESSAGE), enter)
        }

        onPlayerInit {
            if (player.stranglewoodProgress < STRANGLEWOOD_UNLOCKED) {
                player.stranglewoodProgress = STRANGLEWOOD_UNLOCKED
            }
        }

        onEnterObject { enterInstance() }
        // "Leave" is the second option, and the shared exit only handles the first.
        onOpLoc2("loc.vardorvis_exit") { leaveArena() }
        ARENA_ESCAPE_LOCS.forEach { loc -> onOpLoc5(loc) { leaveArena() } }
    }

    private suspend fun ProtectedAccess.leaveArena() {
        withInstanceLeaveTransition { defaultLeaveFlow() }
    }

    private suspend fun ProtectedAccess.enterInstance() {
        val owned = player.uuid?.let { manager.sessionOwnedBy(key, it) }
        if (owned == null && confirmAwakening()) {
            pendingAwakened += player
        }
        try {
            defaultInstanceEntry()
        } finally {
            pendingAwakened.remove(player)
        }
    }

    private suspend fun ProtectedAccess.confirmAwakening(): Boolean {
        if (AWAKENERS_ORB !in inv) {
            return false
        }
        return choice2(
            "Yes.",
            true,
            "No.",
            false,
            title = "Consume the awakener's orb to awaken Vardorvis?",
        )
    }

    private fun markAwakened(npc: Npc) {
        npc.vars["varn.awakened_state"] = 1
        npc.vars["varn.skip_killcount"] = 1
        npc.baseHitpointsLvl *= 2
        npc.hitpoints = npc.baseHitpointsLvl
        VardorvisScaling.apply(npc)
    }

    companion object {
        const val KEY: String = "vardorvis"

        val OUTSIDE: CoordGrid = CoordGrid(1117, 3428)

        private const val STRANGLEWOOD_VARBIT = "varbit.dt2_stranglewood"

        private const val STRANGLEWOOD_UNLOCKED = 37

        private const val ARENA_REGION = 4405

        private const val AWAKENED_TIME_KEY = "vardorvis_awakened"

        private const val AWAKENERS_ORB = "obj.dt2_awakeners_orb"

        private const val ENTER_MESSAGE = "You enter the ritual site."

        private val ARENA_ESCAPE_LOCS =
            arrayOf(
                "loc.vardorvis_escape_1",
                "loc.vardorvis_escape_2",
                "loc.vardorvis_escape_3",
            )

        private val INSTANCE =
            InstanceArea.copyRegions(
                regionIds = listOf(ARENA_REGION),
                npcSpawns = listOf(InstanceNpc("npc.vardorvis", CoordGrid(1128, 3417, 0))),
            )
    }
}
