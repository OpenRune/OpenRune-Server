package org.rsmod.content.minigames.tempoross.scripts

import jakarta.inject.Inject
import org.rsmod.api.attr.AttributeKey
import org.rsmod.api.config.constants
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseFishingLvl
import org.rsmod.api.player.stat.constructionLvl
import org.rsmod.api.player.stat.fishingLvl
import org.rsmod.api.random.GameRandom
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.script.onOpNpcU
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.minigames.tempoross.TemporossAmmo
import org.rsmod.content.minigames.tempoross.TemporossEncounter
import org.rsmod.content.minigames.tempoross.TemporossEncounterManager
import org.rsmod.content.minigames.tempoross.TemporossEnvironment
import org.rsmod.content.minigames.tempoross.TemporossHarpoons
import org.rsmod.content.minigames.tempoross.configs.TemporossConstants
import org.rsmod.content.skills.fishing.scripts.HarpoonCharges
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class TemporossArenaScript
@Inject
constructor(
    private val encounters: TemporossEncounterManager,
    private val environment: TemporossEnvironment,
    private val random: GameRandom,
    private val xpMods: XpModifiers,
) : PluginScript() {

    override fun ScriptContext.startup() {
        for (npc in TemporossConstants.FISHING_SPOTS.map { it.npc }.distinct()) {
            onOpNpc1(npc) { attemptFish(it.npc) }
        }
        onOpNpc1(TemporossConstants.SPECIAL_FISHING_SPOT) { attemptFish(it.npc) }

        onOpNpc1(TemporossConstants.SPIRIT_POOL_ACTIVE) { harpoonPool(it.npc) }
        onOpNpc1(TemporossConstants.SPIRIT_POOL_INACTIVE) { harpoonPool(it.npc) }

        for (spawn in TemporossConstants.AMMO_CRATES) {
            onOpNpc1(spawn.npc) { fillCrate(it.npc) }
            onOpNpc4(spawn.npc) { checkAmmo(it.npc) }
        }

        onOpLoc1(TemporossConstants.SHRINE) { cookHarpoonfish(it.loc) }
        onOpLocU(TemporossConstants.SHRINE, TemporossConstants.RAW_HARPOONFISH) {
            cookHarpoonfish(it.loc)
        }

        for (pump in TemporossConstants.PUMPS) {
            onOpLoc1(pump) { fillWater(it.loc) }
            onOpLocU(pump, TemporossConstants.BUCKET) { fillWater(it.loc) }
        }

        for (anchor in TemporossConstants.ANCHOR_OPS) {
            onOpLoc1(anchor) { useAnchor(it.loc) }
            onOpLocU(anchor, TemporossConstants.ROPE) { useAnchor(it.loc) }
            onOpLocU(anchor, TemporossConstants.HAMMER) { useAnchor(it.loc) }
            onOpLocU(anchor, TemporossConstants.IMCANDO_HAMMER) { useAnchor(it.loc) }
        }
        onOpNpc1(TemporossConstants.FIRE_NPC) { douseFire(it.npc) }
        onOpNpcU(TemporossConstants.FIRE_NPC) {
            if (it.objType.internalName == TemporossConstants.WATER_BUCKET) {
                douseFire(it.npc)
            }
        }

        onOpLoc1(TemporossConstants.CRATE_HARPOON) {
            takeSupplies(TemporossConstants.HARPOON, "Harpoon", 1)
        }
        onOpLoc1(TemporossConstants.CRATE_BUCKET) {
            takeSupplies(TemporossConstants.BUCKET, "Bucket", 1)
        }
        onOpLocU(TemporossConstants.CRATE_BUCKET, TemporossConstants.BUCKET) {
            takeSupplies(TemporossConstants.BUCKET, "Bucket", 1)
        }
        onOpLoc1(TemporossConstants.CRATE_ROPE) {
            takeSupplies(TemporossConstants.ROPE, "Rope", 1)
        }
        onOpLoc1(TemporossConstants.CRATE_HAMMER) {
            takeSupplies(TemporossConstants.HAMMER, "Hammer", 1)
        }
    }

    private fun ProtectedAccess.attemptFish(spot: Npc) {
        val game = encounters.gameForPlayer(player) ?: run { resetAnim(); return }
        if (!encounters.canAct(player, game)) {
            resetAnim()
            return
        }
        if (!encounters.ownsNpc(game, spot)) {
            resetAnim()
            return
        }
        if (!game.canFish()) {
            resetAnim()
            mes("The fish have scattered - Tempoross is vulnerable. Harpoon the spirit pools.")
            return
        }
        val harpoon = TemporossHarpoons.find(player)
        if (harpoon == null) {
            resetAnim()
            mes("You need a harpoon to fish here.")
            return
        }
        if (inv.isFull() && !canBarrelStore()) {
            resetAnim()
            mes("You can't carry any more fish.")
            return
        }

        if (actionDelay < mapClock || skillAnimDelay < mapClock) {
            actionDelay = maxOf(actionDelay, mapClock + TemporossConstants.FISH_INTERVAL_TICKS)
            skillAnimDelay = mapClock + TemporossConstants.FISH_INTERVAL_TICKS
            anim(TemporossHarpoons.animation(harpoon))
            spam("You start harpooning fish.")
            opNpc1(spot)
            return
        }
        if (skillAnimDelay <= mapClock) {
            skillAnimDelay = mapClock + TemporossConstants.FISH_INTERVAL_TICKS
            anim(TemporossHarpoons.animation(harpoon))
        }
        if (actionDelay == mapClock) {
            actionDelay = mapClock + TemporossConstants.FISH_INTERVAL_TICKS
            val level = player.fishingLvl
            if (random.of(256) < TemporossHarpoons.catchChance(level, harpoon.tier)) {
                if (!awardCatch(game, harpoon)) return
                if (!inv.isFull() && game.specialSpot === spot && random.of(2) == 0) {
                    if (!awardCatch(game, TemporossHarpoons.find(player) ?: harpoon, message = false, allowExtra = false)) return
                    spam("You manage to catch an extra harpoonfish as it jumps out of the water.")
                }
            }
        }
        if (!encounters.isVulnerable(game)) {
            opNpc1(spot)
        } else {
            resetAnim()
        }
    }

    private fun ProtectedAccess.awardCatch(
        game: TemporossEncounter,
        harpoon: TemporossHarpoons.Harpoon,
        message: Boolean = true,
        allowExtra: Boolean = true,
    ): Boolean {
        val infernal =
            harpoon.infernal &&
                HarpoonCharges.infernalCookingEnabled(player) &&
                random.of(3) == 0
        val crystal = harpoon.crystal && random.of(3) == 0
        val fish =
            when {
                infernal -> TemporossConstants.COOKED_HARPOONFISH
                crystal -> TemporossConstants.CRYSTAL_HARPOONFISH
                else -> TemporossConstants.RAW_HARPOONFISH
            }
        val stored = barrelStore(fish)
        if (!stored) {
            val add = invAdd(inv, fish, 1)
            if (!add.success) {
                resetAnim()
                mes("You can't carry any more fish.")
                return false
            }
        }
        encounters.awardPoints(player, game, TemporossConstants.POINTS_CATCH)
        val xp = TemporossConstants.catchXp(player.baseFishingLvl) * xpMods.get(player, "stat.fishing")
        statAdvance("stat.fishing", xp)
        if (infernal) {
            HarpoonCharges.consumeInfernal(player)
            statAdvance("stat.cooking", 5.0)
            encounters.awardPoints(player, game, TemporossConstants.POINTS_COOK)
        }
        if (crystal) {
            HarpoonCharges.consumeCrystal(player)
        }
        if (harpoon.obj == null) {
            statAdvance("stat.strength", 10.0)
        }
        val flakes =
            allowExtra &&
                inv.objs.count { it == null } > 1 &&
                invTotal(inv, TemporossConstants.SPIRIT_FLAKES) > 0
        if (flakes) {
            invDel(inv, TemporossConstants.SPIRIT_FLAKES, 1)
        }
        if (allowExtra) {
            rollExtraFish(harpoon, flakes)
        }
        if (message) {
            spam(
                when {
                    infernal -> "Your infernal harpoon cooks the harpoonfish as you catch it."
                    crystal -> "You catch a crystallised harpoonfish!"
                    else -> "You catch a harpoonfish!"
                },
            )
        }
        return true
    }

    private fun ProtectedAccess.rollExtraFish(harpoon: TemporossHarpoons.Harpoon, flakes: Boolean) {
        val blessing = radasBlessingChance()
        val chance = (if (flakes) TemporossConstants.SPIRIT_FLAKES_EXTRA_CHANCE else 0) + blessing
        if (chance <= 0 || inv.isFull() || random.of(100) >= chance) return
        val infernal =
            harpoon.infernal &&
                HarpoonCharges.infernalCookingEnabled(player) &&
                random.of(3) == 0
        val crystal = harpoon.crystal && random.of(3) == 0
        val fish =
            when {
                infernal -> TemporossConstants.COOKED_HARPOONFISH
                crystal -> TemporossConstants.CRYSTAL_HARPOONFISH
                else -> TemporossConstants.RAW_HARPOONFISH
            }
        if (!barrelStore(fish) && !invAdd(inv, fish, 1).success) return
        if (infernal) {
            HarpoonCharges.consumeInfernal(player)
        }
        if (crystal) {
            HarpoonCharges.consumeCrystal(player)
        }
        spam(
            if (flakes) {
                "You catch an extra harpoonfish."
            } else {
                "Rada's blessing enabled you to catch an extra fish."
            },
        )
    }

    private fun ProtectedAccess.radasBlessingChance(): Int =
        when {
            TemporossConstants.RADA_BLESSINGS[3] in player.worn -> 8
            TemporossConstants.RADA_BLESSINGS[2] in player.worn -> 6
            TemporossConstants.RADA_BLESSINGS[1] in player.worn -> 4
            TemporossConstants.RADA_BLESSINGS[0] in player.worn -> 2
            else -> 0
        }

    private fun ProtectedAccess.barrelStore(item: String): Boolean {
        if (item != TemporossConstants.RAW_HARPOONFISH) return false
        if (!canBarrelStore()) return false
        val store = player.attr.getOrPut(FISH_BARREL_ATTR) { mutableMapOf() }
        store[item] = (store[item] ?: 0) + 1
        return true
    }

    private fun ProtectedAccess.canBarrelStore(): Boolean {
        if (TemporossConstants.OPEN_FISH_BARRELS.none { it in inv }) return false
        val store = player.attr.getOrPut(FISH_BARREL_ATTR) { mutableMapOf() }
        return store.values.sum() < TemporossConstants.FISH_BARREL_CAPACITY
    }

    private fun ProtectedAccess.cookHarpoonfish(shrine: BoundLocInfo) {
        val game = encounters.gameForPlayer(player) ?: run { resetAnim(); return }
        if (!encounters.canAct(player, game)) {
            resetAnim()
            return
        }
        if (TemporossConstants.RAW_HARPOONFISH !in inv) {
            resetAnim()
            mes("You have no raw harpoonfish to cook.")
            return
        }
        if (actionDelay < mapClock || skillAnimDelay < mapClock) {
            actionDelay = maxOf(actionDelay, mapClock + TemporossConstants.COOK_INTERVAL_TICKS)
            skillAnimDelay = mapClock + TemporossConstants.COOK_INTERVAL_TICKS
            anim(TemporossConstants.COOK_ANIM)
            opLoc1(shrine)
            return
        }
        if (skillAnimDelay <= mapClock) {
            skillAnimDelay = mapClock + TemporossConstants.COOK_INTERVAL_TICKS
            anim(TemporossConstants.COOK_ANIM)
        }
        if (actionDelay == mapClock) {
            actionDelay = mapClock + TemporossConstants.COOK_INTERVAL_TICKS
            val cooked =
                invReplace(
                    inv,
                    TemporossConstants.RAW_HARPOONFISH,
                    1,
                    TemporossConstants.COOKED_HARPOONFISH,
                )
            if (!cooked.success) {
                resetAnim()
                return
            }
            encounters.awardPoints(player, game, TemporossConstants.POINTS_COOK)
            statAdvance("stat.cooking", 10.0)
            spam("You successfully cook a harpoonfish.")
        }
        if (TemporossConstants.RAW_HARPOONFISH in inv && encounters.isPlaying(game)) {
            opLoc1(shrine)
        } else {
            resetAnim()
        }
    }

    private fun ProtectedAccess.fillCrate(crate: Npc) {
        val game = encounters.gameForPlayer(player) ?: run { resetAnim(); return }
        if (!encounters.ownsNpc(game, crate)) {
            resetAnim()
            return
        }
        if (!encounters.canAct(player, game)) {
            resetAnim()
            return
        }
        val cannon = encounters.cannonIndex(game, crate) ?: run { resetAnim(); return }
        if (mapClock < game.cannons[cannon].disabledUntil) {
            resetAnim()
            mes("The cannon is electrified; you can't load it right now.")
            return
        }
        encounters.trackLoader(game, player, cannon)
        val raw = invTotal(inv, TemporossConstants.RAW_HARPOONFISH)
        val cooked = invTotal(inv, TemporossConstants.COOKED_HARPOONFISH)
        val crystal = invTotal(inv, TemporossConstants.CRYSTAL_HARPOONFISH)
        if (raw + cooked + crystal == 0) {
            resetAnim()
            encounters.untrackLoader(game, player)
            mes("You have no harpoonfish to load.")
            return
        }
        if (actionDelay < mapClock || skillAnimDelay < mapClock) {
            actionDelay = maxOf(actionDelay, mapClock + TemporossConstants.LOAD_INTERVAL_TICKS)
            skillAnimDelay = mapClock + TemporossConstants.LOAD_INTERVAL_TICKS
            spam("You start loading harpoonfish into the cannon.")
            anim(TemporossConstants.LOAD_ANIM, delay = 1)
            opNpc1(crate)
            return
        }
        if (skillAnimDelay <= mapClock) {
            skillAnimDelay = mapClock + TemporossConstants.LOAD_INTERVAL_TICKS
        }
        var remaining = raw + cooked + crystal
        if (actionDelay == mapClock) {
            actionDelay = mapClock + TemporossConstants.LOAD_INTERVAL_TICKS
            anim(TemporossConstants.LOAD_ANIM, delay = 1)
            val loadCooked = cooked > 0
            val loadCrystal = !loadCooked && crystal > 0
            val obj =
                when {
                    loadCooked -> TemporossConstants.COOKED_HARPOONFISH
                    loadCrystal -> TemporossConstants.CRYSTAL_HARPOONFISH
                    else -> TemporossConstants.RAW_HARPOONFISH
                }
            val del = invDel(inv, obj, 1)
            if (!del.success) {
                resetAnim()
                return
            }
            remaining -= 1
            val points =
                if (loadCooked) {
                    TemporossConstants.POINTS_DEPOSIT_COOKED
                } else {
                    TemporossConstants.POINTS_DEPOSIT_RAW
                }
            val ammo =
                when {
                    loadCooked -> TemporossAmmo.Cooked
                    loadCrystal -> TemporossAmmo.Crystal
                    else -> TemporossAmmo.Raw
                }
            encounters.load(game, cannon, ammo)
            encounters.trackCannonLoaded(player, game, cannon)
            encounters.awardPoints(player, game, points)
            soundSynth(TemporossConstants.LOAD_SOUND)
            val multiplier =
                if (loadCrystal) TemporossConstants.CRYSTAL_DEPOSIT_XP_MULTIPLIER else 1.0
            val xp =
                TemporossConstants.depositXp(player.baseFishingLvl) *
                    multiplier *
                    xpMods.get(player, "stat.fishing")
            statAdvance("stat.fishing", xp)
        }
        if (remaining > 0 && encounters.isPlaying(game)) {
            opNpc1(crate)
        } else {
            encounters.untrackLoader(game, player)
            resetAnim()
        }
    }

    private fun ProtectedAccess.checkAmmo(crate: Npc) {
        val game = encounters.gameForPlayer(player) ?: return
        if (!encounters.ownsNpc(game, crate)) return
        if (!encounters.canAct(player, game)) return
        val index = encounters.cannonIndex(game, crate) ?: return
        val ammo = game.cannons[index].ammunition
        val raw = ammo.count { it == TemporossAmmo.Raw }
        val cooked = ammo.count { it == TemporossAmmo.Cooked }
        val crystal = ammo.count { it == TemporossAmmo.Crystal }
        mes("The crate contains $raw raw, $cooked cooked and $crystal crystallised harpoonfish.")
    }

    private fun ProtectedAccess.harpoonPool(pool: Npc) {
        val game = encounters.gameForPlayer(player) ?: run { resetAnim(); return }
        if (!encounters.canAct(player, game)) {
            resetAnim()
            return
        }
        if (!encounters.ownsNpc(game, pool)) {
            resetAnim()
            return
        }
        if (!encounters.isVulnerable(game)) {
            resetAnim()
            mes("The spirit pool is dormant. Load the cannons to weaken Tempoross first.")
            return
        }
        val harpoon = TemporossHarpoons.find(player)
        if (harpoon == null) {
            resetAnim()
            mes("You need a harpoon to fish here.")
            return
        }
        if (actionDelay < mapClock || skillAnimDelay < mapClock) {
            actionDelay = maxOf(actionDelay, mapClock + TemporossConstants.POOL_INTERVAL_TICKS)
            skillAnimDelay = mapClock + TemporossConstants.POOL_INTERVAL_TICKS
            anim(TemporossHarpoons.animation(harpoon))
            opNpc1(pool)
            return
        }
        if (skillAnimDelay <= mapClock) {
            skillAnimDelay = mapClock + TemporossConstants.POOL_INTERVAL_TICKS
            anim(TemporossHarpoons.animation(harpoon))
        }
        if (actionDelay == mapClock) {
            actionDelay = mapClock + TemporossConstants.POOL_INTERVAL_TICKS
            val drain =
                random.of(
                    TemporossConstants.ESSENCE_DAMAGE_MIN,
                    TemporossConstants.ESSENCE_DAMAGE_MAX,
                )
            encounters.drainEssence(game, drain)
            encounters.awardPoints(player, game, TemporossConstants.POINTS_SCATTER)
            val xp = TemporossConstants.poolXp(player.baseFishingLvl) * xpMods.get(player, "stat.fishing")
            statAdvance("stat.fishing", xp)
            if (harpoon.crystal) {
                HarpoonCharges.consumeCrystal(player)
            }
            val id = player.uuid
            if (id != null) {
                val ticks = (game.poolTicks[id] ?: 0) + 1
                game.poolTicks[id] = ticks
                player.runEnergy =
                    minOf(
                        constants.run_max_energy,
                        player.runEnergy + constants.run_max_energy * 3 / 100,
                    )
            }
            spam("The glowing fish scatter, shedding their magical scales.")
        }
        if (encounters.isVulnerable(game)) {
            opNpc1(pool)
        } else {
            resetAnim()
        }
    }

    private fun ProtectedAccess.fillWater(pump: BoundLocInfo) {
        val game = encounters.gameForPlayer(player) ?: run { resetAnim(); return }
        if (!encounters.canAct(player, game)) {
            resetAnim()
            return
        }
        if (TemporossConstants.BUCKET !in inv) {
            resetAnim()
            mes("You have no empty buckets to fill.")
            return
        }
        if (actionDelay > mapClock) {
            opLoc1(pump)
            return
        }
        actionDelay = mapClock + 1
        val filled = invReplace(inv, TemporossConstants.BUCKET, 1, TemporossConstants.WATER_BUCKET)
        if (!filled.success) {
            resetAnim()
            return
        }
        spam("You fill the bucket with water.")
        if (TemporossConstants.BUCKET in inv) {
            opLoc1(pump)
        } else {
            resetAnim()
        }
    }

    private suspend fun ProtectedAccess.useAnchor(loc: BoundLocInfo) {
        val game = encounters.gameForPlayer(player) ?: run { resetAnim(); return }
        if (!encounters.isPlaying(game)) {
            resetAnim()
            return
        }
        val index = environment.anchorIndex(game, loc) ?: return
        if (player !in game.tethers && !encounters.canAct(player, game)) {
            resetAnim()
            return
        }
        if (index !in game.brokenAnchors) {
            environment.tether(game, player, index)
            return
        }
        if (!encounters.canAct(player, game)) {
            resetAnim()
            return
        }
        val imcando =
            TemporossConstants.IMCANDO_HAMMER in inv ||
                TemporossConstants.IMCANDO_HAMMER in worn ||
                TemporossConstants.IMCANDO_HAMMER_OFFHAND in worn
        if (TemporossConstants.HAMMER !in inv && !imcando) {
            resetAnim()
            mesbox(
                "You need a hammer to repair the ${if (TemporossConstants.ANCHORS[index].mast) "mast" else "totem pole"}.",
            )
            return
        }
        if (actionDelay < mapClock || skillAnimDelay < mapClock) {
            actionDelay = maxOf(actionDelay, mapClock + TemporossConstants.REPAIR_INTERVAL_TICKS)
            skillAnimDelay = mapClock + TemporossConstants.REPAIR_INTERVAL_TICKS
            anim(
                if (imcando) {
                    TemporossConstants.REPAIR_IMCANDO_ANIM
                } else {
                    TemporossConstants.REPAIR_ANIM
                },
            )
            opLoc1(loc)
            return
        }
        if (actionDelay > mapClock) {
            opLoc1(loc)
            return
        }
        if (environment.repair(game, index)) {
            encounters.trackRepair(player, game)
            encounters.awardPoints(player, game, TemporossConstants.POINTS_REPAIR)
            if (player.vars[TemporossConstants.POH_HOUSE_VARBIT] > 0) {
                statAdvance("stat.construction", player.constructionLvl * 4.0)
            }
            spam(
                "You repair the ${if (TemporossConstants.ANCHORS[index].mast) "mast" else "totem pole"}.",
            )
        }
        resetAnim()
    }

    private fun ProtectedAccess.douseFire(npc: Npc) {
        val game = encounters.gameForPlayer(player) ?: run { resetAnim(); return }
        if (!encounters.canAct(player, game) || !environment.hasFire(game, npc)) {
            resetAnim()
            return
        }
        if (TemporossConstants.WATER_BUCKET !in inv) {
            resetAnim()
            mes("You need a bucket of water to extinguish the fire.")
            return
        }
        if (actionDelay > mapClock) {
            opNpc1(npc)
            return
        }
        val used =
            invReplace(
                inv,
                TemporossConstants.WATER_BUCKET,
                1,
                TemporossConstants.BUCKET,
            )
        if (!used.success) {
            resetAnim()
            return
        }
        check(environment.douse(game, npc))
        encounters.trackDouse(player, game)
        actionDelay = mapClock + 3
        anim(TemporossConstants.THROW_WATER_ANIM)
        encounters.awardPoints(player, game, TemporossConstants.POINTS_REPAIR)
        spam("You extinguish the fire.")
    }

    private fun ProtectedAccess.takeSupplies(obj: String, label: String, count: Int) {
        val game = encounters.gameForPlayer(player) ?: return
        if (!encounters.canAct(player, game)) return
        if (count <= 0) return
        if (inv.isFull()) {
            mes("You don't have room for that.")
            return
        }
        val space = inv.freeSpace().coerceAtMost(count)
        if (space <= 0) return
        val added = invAdd(inv, obj, space)
        if (!added.success) return
        mes(
            if (space == 1) {
                "You take a $label from the crate."
            } else {
                "You take $space ${label}s from the crate."
            },
        )
    }

    private companion object {
        private val FISH_BARREL_ATTR =
            AttributeKey<MutableMap<String, Int>>(persistenceKey = "fish_barrel")
    }
}
