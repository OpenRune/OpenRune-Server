package org.rsmod.content.skills.construction.games

import dev.openrune.types.NpcMode
import dev.openrune.types.NpcServerType
import jakarta.inject.Inject
import kotlin.math.abs
import kotlin.random.Random
import org.rsmod.api.combat.commons.magic.MagicSpell
import org.rsmod.api.invtx.invDel
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.output.mes
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.magicLvl
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onApNpcT
import org.rsmod.api.script.onProtectedEvent
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.table.construction.ConstructionElementalOrbRow
import org.rsmod.content.skills.construction.HouseSession
import org.rsmod.content.skills.construction.PohInstance
import org.rsmod.content.skills.construction.rooms.PohLocResolver
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.PlayerList
import org.rsmod.game.entity.player.PlayerUid
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class ElementalBalance
@Inject
constructor(
    private val pohInstance: PohInstance,
    private val npcRepo: NpcRepository,
    private val prizeChest: PrizeChest,
    private val playerList: PlayerList,
    private val spells: MagicSpellRegistry,
) : PluginScript() {

    private enum class Element {
        FIRE,
        WATER,
        EARTH,
        AIR,
    }

    private class SpellInfo(val element: Element, val power: Int, val spell: MagicSpell)

    private class Round(
        val session: HouseSession,
        val look: ConstructionElementalOrbRow,
        val orb: Npc,
        var fireWater: Int = 0,
        var earthAir: Int = 0,
        val participants: MutableList<PlayerUid> = mutableListOf(),
        var turnIdx: Int = 0,
    )

    private val rounds = HashMap<HouseSession, Round>()

    override fun ScriptContext.startup() {
        val rows = ConstructionElementalOrbRow.all()
        for (row in rows) {
            val locId =
                PohLocResolver.requireLocId(row.orb, op = 1, action = "Activate elemental balance")
            onProtectedEvent<LocEvents.Op1>(locId) { startOrJoin(row, it.loc.coords) }
        }
        val orbTypes = rows.flatMap { it.red + it.blue + it.green + it.cyan + it.white }
        val catalog = elementalSpells()
        for (orbType in orbTypes) {
            for (info in catalog) {
                val component = info.spell.component
                onApNpcT(orbType, component) { castOnOrb(it.npc, info) }
            }
        }
        pohInstance.addLeaveListener { leaveCleanup(it) }
        pohInstance.addCloseListener { rounds[it]?.let(::endRound) }
    }

    private fun elementalSpells(): List<SpellInfo> {
        val powers = mapOf("strike" to 1, "bolt" to 2, "blast" to 3, "wave" to 4, "surge" to 5)
        return spells.combatSpells().mapNotNull { spell ->
            val name = spell.name.lowercase()
            val element =
                when {
                    name.startsWith("fire") -> Element.FIRE
                    name.startsWith("water") -> Element.WATER
                    name.startsWith("earth") -> Element.EARTH
                    name.startsWith("wind") -> Element.AIR
                    else -> return@mapNotNull null
                }
            val power = powers.entries.firstOrNull { name.endsWith(it.key) }?.value
                ?: return@mapNotNull null
            SpellInfo(element, power, spell)
        }
    }

    private suspend fun ProtectedAccess.startOrJoin(
        look: ConstructionElementalOrbRow,
        locCoords: CoordGrid,
    ) {
        val session = pohInstance.sessionOf(player)
        if (session == null) {
            mes("You can only play elemental balance inside a house.")
            return
        }
        val existing = rounds[session]
        if (existing != null) {
            if (player.uid !in existing.participants) {
                existing.participants.add(player.uid)
                mes("You join the elemental balance game.")
            } else {
                mes("Cast elemental spells on the orb to balance it to pure white.")
            }
            return
        }
        val orb = Npc(look.white, locCoords)
        npcRepo.add(orb, duration = Int.MAX_VALUE)
        orb.respawns = false
        orb.mode = NpcMode.None
        orb.ignoreCombatInteractions = true
        val round = Round(session, look, orb)
        do {
            round.fireWater = Random.nextInt(-6, 7)
            round.earthAir = Random.nextInt(-6, 7)
        } while (isWhite(round))
        round.participants.add(player.uid)
        rounds[session] = round
        refreshOrb(round)
        mes("The orb swirls with elemental energy. Balance it to pure white!")
        mes(orbDescription(round))
        with(prizeChest) { offerPrize(PrizeGame.ElementalBalance) }
    }

    private fun ProtectedAccess.castOnOrb(npc: Npc, info: SpellInfo) {
        val round = rounds.values.firstOrNull { it.orb === npc } ?: return
        if (round.participants.size > 1 && round.participants[round.turnIdx] != player.uid) {
            mes("It's not your turn.")
            return
        }
        if (player.magicLvl < info.spell.levelReq) {
            mes("Your Magic level is not high enough to cast that.")
            return
        }
        val missing = info.spell.objReqs.any { inv.count(it.obj.internalName) < it.count }
        if (missing) {
            mes("You need the runes in your inventory to cast that.")
            return
        }
        for (req in info.spell.objReqs) {
            invDel(inv, req.obj.internalName, req.count)
        }
        anim(castAnim(info.power))
        applyCast(round, info)
        refreshOrb(round)
        if (isWhite(round)) {
            mes("The orb glows pure white - perfectly balanced!")
            prizeChest.award(player, PrizeGame.ElementalBalance)
            endRound(round)
            return
        }
        mes(orbDescription(round))
        if (round.participants.size > 1) {
            round.turnIdx = (round.turnIdx + 1) % round.participants.size
        }
    }

    private fun applyCast(round: Round, info: SpellInfo) {
        when (info.element) {
            Element.FIRE -> round.fireWater = (round.fireWater + info.power).coerceIn(-6, 6)
            Element.WATER -> round.fireWater = (round.fireWater - info.power).coerceIn(-6, 6)
            Element.EARTH -> round.earthAir = (round.earthAir + info.power).coerceIn(-6, 6)
            Element.AIR -> round.earthAir = (round.earthAir - info.power).coerceIn(-6, 6)
        }
    }

    private fun isWhite(round: Round): Boolean = round.fireWater == 0 && round.earthAir == 0

    private fun orbDescription(round: Round): String {
        val parts = mutableListOf<String>()
        if (round.fireWater > 0) parts.add("red ${round.fireWater}")
        if (round.fireWater < 0) parts.add("blue ${-round.fireWater}")
        if (round.earthAir > 0) parts.add("green ${round.earthAir}")
        if (round.earthAir < 0) parts.add("cyan ${-round.earthAir}")
        return "The orb glows ${parts.joinToString(" and ")}. Cast opposing elements to balance it."
    }

    private fun variantOf(round: Round): NpcServerType {
        val orb = round.look
        if (isWhite(round)) return orb.white
        val (balance, positive, negative) =
            if (abs(round.fireWater) >= abs(round.earthAir)) {
                Triple(round.fireWater, orb.red, orb.blue)
            } else {
                Triple(round.earthAir, orb.green, orb.cyan)
            }
        return (if (balance > 0) positive else negative)[abs(balance) - 1]
    }

    private fun refreshOrb(round: Round) {
        round.orb.transmog(variantOf(round), duration = Int.MAX_VALUE)
    }

    private fun endRound(round: Round) {
        prizeChest.endOffer(round.session, PrizeGame.ElementalBalance)
        npcRepo.del(round.orb, duration = Int.MAX_VALUE)
        rounds.remove(round.session)
    }

    private fun leaveCleanup(player: Player) {
        val round = rounds.values.firstOrNull { player.uid in it.participants } ?: return
        round.participants.remove(player.uid)
        if (round.turnIdx >= round.participants.size) round.turnIdx = 0
        if (round.participants.isEmpty()) endRound(round)
    }

    private fun castAnim(power: Int): String =
        when (power) {
            4 -> "seq.human_castwave"
            5 -> "seq.human_cast_surge"
            else -> "seq.human_caststrike"
        }
}
