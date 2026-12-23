package org.rsmod.content.quest.area.morytania.naturespirit

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.basePrayerLvl
import org.rsmod.api.player.stat.prayerLvl
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLocU
import org.rsmod.content.quest.area.morytania.naturespirit.FillimanTarlock.Companion.CASTING
import org.rsmod.content.quest.area.morytania.naturespirit.FillimanTarlock.Companion.burst
import org.rsmod.content.quest.area.morytania.naturespirit.FillimanTarlock.Companion.star
import org.rsmod.content.quest.area.morytania.naturespirit.FillimanTarlock.Companion.understandsGhosts
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.BLESSED_SICKLE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.COMPLETE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.EMPTY_POUCH
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.ENTERED_GROTTO
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.RITUAL_DONE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SICKLE
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.SICKLE_BLESSED
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.THREE_GHASTS
import org.rsmod.content.quest.area.morytania.naturespirit.NatureSpirit.Companion.TRANSFORMED
import org.rsmod.content.quest.manager.afterQuestScroll
import org.rsmod.game.entity.Npc
import org.rsmod.game.inv.isType
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** The grotto below the tree. Once the quest is over the player gets to see its upper level. */
class NatureGrotto
@Inject
constructor(
    private val quest: NatureSpirit,
    private val visits: SpiritVisits,
    private val world: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        for (exit in listOf("loc.underground_rootwall_door", "loc.underground_rootwall_door_green")) {
            onOpLoc1(exit) { leave() }
        }
        onOpLoc1(GROTTO) { search() }
        onOpLoc1(ALTAR) { pray() }
        for (water in listOf(GROTTO, ALTAR)) {
            onOpLocU(water, SICKLE) { dipSickle(it.invSlot) }
        }
    }

    fun isInside(coords: CoordGrid): Boolean =
        coords.x in WEST_WALL..EAST_WALL && coords.z in SOUTH_WALL..NORTH_WALL

    fun ProtectedAccess.enter() {
        if (quest.hasReached(player, COMPLETE)) {
            telejump(ENTRANCE.copy(level = 1))
            return
        }
        mes(BEAUTIFULLY_TENDED)
        telejump(ENTRANCE)
        quest.advance(player, RITUAL_DONE..RITUAL_DONE, ENTERED_GROTTO)
    }

    private suspend fun ProtectedAccess.leave() {
        arriveDelay()
        mes("You prepare to exit the Druid's grotto.")
        delay(1)
        mes("You crawl back out of the grotto.")
        telejump(OUTSIDE)
    }

    private suspend fun ProtectedAccess.search() {
        arriveDelay()
        val waiting = visits.find(player)
        if (waiting != null) {
            speak(waiting)
            return
        }
        val tile = mapFindSquareLineOfWalk(coords, minRadius = 1, maxRadius = 5) ?: return
        val transformed = quest.stage(player) >= TRANSFORMED
        val form = if (transformed) SpiritVisits.NATURE_SPIRIT else SpiritVisits.GHOST
        val spirit = visits.summon(player, form, tile, VISIT_TICKS)
        if (transformed) {
            soundSynth("synth.spirit_transform")
        }
        speak(spirit)
    }

    suspend fun ProtectedAccess.speak(spirit: Npc) {
        if (!player.understandsGhosts()) {
            // UNVERIFIED: every recorded player wore the amulet down here as well.
            startDialogue(spirit) { chatNpc(sad, "Ahhrs Oooohh arhhhhAHhhh.") }
            return
        }
        when (quest.stage(player)) {
            ENTERED_GROTTO -> startDialogue(spirit) { transformation(spirit) }
            TRANSFORMED -> startDialogue(spirit) { askForSickle(spirit) }
            in SICKLE_BLESSED until THREE_GHASTS -> startDialogue(spirit) { askAboutGhasts() }
            THREE_GHASTS -> startDialogue(spirit) { farewell(spirit) }
            else -> mes("This spirit seems to be busy.")
        }
    }

    private suspend fun Dialogue.transformation(spirit: Npc) {
        chatNpc(
            neutral,
            "Well, hello there again, I was just enjoying the grotto. Many thanks for your help, " +
                "I couldn't have become a Spirit of nature without you.",
        )
        chatNpc(
            neutral,
            "I must complete the transformation now. Just stand there and watch the show, " +
                "apparently it's quite good!",
        )
        access.ifClose()
        delay(1)
        spirit.anim(CASTING, delay = 5)
        for (source in TRANSFORMATION_SOURCES) {
            world.projAnim(
                ProjAnim.fromCoordToCoord(
                    source,
                    spirit.coords,
                    star(),
                    "projanim.filliman_transformation",
                )
            )
        }
        access.soundSynth("synth.spirit_transform", delay = 30)
        delay(1)
        world.burst(spirit.coords)
        delay(1)
        quest.advance(player, ENTERED_GROTTO..ENTERED_GROTTO, TRANSFORMED)
        spirit.spotanim("spotanim.druidicspirit_effect", height = 64)
        spirit.transmog(
            checkNotNull(ServerCacheManager.getNpc(SpiritVisits.NATURE_SPIRIT)),
            Int.MAX_VALUE,
        )
        chatNpc(
            neutral,
            "Hmmm, good, the transformation is complete. Now, my friend, in return for your " +
                "assistance, I will help you to kill the Ghasts. First bring to me a silver " +
                "sickle so that I can bless it for you.",
        )
        chatPlayer(neutral, "A silver sickle? What's that?")
        chatNpc(
            neutral,
            "The sickle is the symbol and weapon of the Druid, you need to construct one of " +
                "silver so that I can bless it, with its powers you will be able to defeat the " +
                "Ghasts of Mort Myre.",
        )
        aboutTheSickle()
    }

    private suspend fun Dialogue.askForSickle(spirit: Npc) {
        chatNpc(neutral, "Have you brought me the silver sickle?")
        if (SICKLE !in player.inv) {
            chatPlayer(neutral, "No sorry, not yet!")
            chatNpc(neutral, "Well, come to me when you have it.")
            aboutTheSickle()
            return
        }
        chatPlayer(neutral, "Yes, here it is. What are you going to do with it?")
        chatNpc(
            neutral,
            "My friend, I will bless it for you and you will then be able to accomplish great " +
                "things. Now then, I must cast the enchantment. You can bless a new sickle by " +
                "dipping it in the holy water of the grotto.",
        )
        access.ifClose()
        access.enchantSickle(spirit)
    }

    private suspend fun Dialogue.aboutTheSickle() {
        while (true) {
            when (
                choice4(
                    "Where would I get a silver sickle?",
                    1,
                    "What will you do to the silver sickle?",
                    2,
                    "How can a blessed sickle help me to defeat the Ghasts?",
                    3,
                    "Ok, thanks.",
                    4,
                )
            ) {
                1 -> {
                    chatPlayer(quiz, "Where would I get a silver sickle?")
                    chatNpc(
                        neutral,
                        "You could make one yourself if you're artisan enough. I've heard of a " +
                            "distant sandy place where you can buy the mould that you require, " +
                            "it's similar in many respects to the creating of a holy symbol.",
                    )
                }
                2 -> {
                    chatPlayer(quiz, "What will you do to the silver sickle?")
                    chatNpc(
                        neutral,
                        "Why, I will give it my blessings so that the very swamp in which you " +
                            "stand will blossom and bloom!",
                    )
                }
                3 -> {
                    chatPlayer(quiz, "How can a blessed sickle help me to defeat the Ghasts?")
                    chatNpc(
                        neutral,
                        "My blessings will entice nature to bloom in Mort Myre! And then with " +
                            "natures harvest you can fill a druids pouch and release the Ghasts " +
                            "from their torment.",
                    )
                }
                else -> {
                    chatPlayer(neutral, "Ok thanks.")
                    return
                }
            }
        }
    }

    private suspend fun ProtectedAccess.enchantSickle(spirit: Npc) {
        spirit.anim(CASTING, delay = 30)
        spotanim("spotanim.druidicspirit_bloom_player_spotanim", delay = 90, height = 200)
        for (source in WATER_TILES) {
            world.projAnim(
                ProjAnim.fromCoordToPlayer(
                    source,
                    player,
                    star(),
                    "projanim.nature_spirit_blessing",
                )
            )
        }
        soundSynth("synth.prayer_recharge", delay = 30)
        delay(1)
        anim("seq.druidicspirit_human_bloom", delay = 30)
        delay(1)
        if (!blessSickle(inv.indexOfFirst { it.isType(SICKLE) })) {
            return
        }
        quest.advance(player, TRANSFORMED..TRANSFORMED, SICKLE_BLESSED)
        delay(3)
        sickleBlessedBox()
        startDialogue(spirit) { sendAfterGhasts() }
    }

    private fun ProtectedAccess.blessSickle(slot: Int): Boolean {
        if (slot !in inv.indices || !inv[slot].isType(SICKLE)) {
            return false
        }
        val blessed = checkNotNull(ServerCacheManager.getItem(BLESSED_SICKLE))
        return invReplaceSlot(inv, slot, count = 1, replacement = blessed).success
    }

    private suspend fun ProtectedAccess.sickleBlessedBox() {
        objbox(
            BLESSED_SICKLE,
            "Your sickle has been blessed!  <col=0000ff>~ If you lose the blessed " +
                "<col=0000ff>sickle, you can bless ~ <col=0000ff>~ a new sickle by dipping it in " +
                "<col=0000ff>the grotto waters. ~",
        )
    }

    private suspend fun Dialogue.sendAfterGhasts() {
        chatNpc(
            neutral,
            "Now you can go forth and make the swamp bloom. Collect natures bounty to fill a " +
                "druids pouch. So armed will the Ghasts be bound to you until, you flee or they " +
                "are defeated.",
        )
        chatNpc(
            neutral,
            "Before I can make this grotto into an Altar of Nature, I need to be sure that the " +
                "Ghasts will be kept at bay. Go forth into Mort Myre and slay three Ghasts. " +
                "You'll be releasing their souls from Mort Myre.",
        )
        if (access.invAdd(player.inv, EMPTY_POUCH).failure) {
            chatNpc(
                neutral,
                "I would give you the druid pouch, but you don't seem to have enough space in " +
                    "your inventory.",
            )
            return
        }
        objbox(EMPTY_POUCH, "The nature spirit gives you an empty pouch.")
        chatNpc(
            neutral,
            "You'll need this in order to collect together natures bounty. When it contains " +
                "items, it will bind the Ghast to you until you flee or it is defeated.",
        )
    }

    private suspend fun Dialogue.askAboutGhasts() {
        chatNpc(
            neutral,
            "Hello again my friend, have you defeated three Ghasts as I asked you?",
        )
        chatPlayer(neutral, "Not yet.")
        chatNpc(neutral, "Well, when you do, please come to me and I'll reward you!")
        while (true) {
            when (
                choice5(
                    "How do I get to attack the Ghasts?",
                    1,
                    "What's this pouch for?",
                    2,
                    "What can I do with this sickle?",
                    3,
                    "I've lost my sickle.",
                    4,
                    "Ok, thanks.",
                    5,
                )
            ) {
                1 -> {
                    chatPlayer(quiz, "How do I get to attack the Ghasts?")
                    chatNpc(
                        neutral,
                        "Go forth and with the sickle make the swamp bloom. Collect natures " +
                            "bounty to fill a druids pouch. So armed will the Ghasts be bound to " +
                            "you until, you flee or they are defeated.",
                    )
                }
                2 -> {
                    chatPlayer(quiz, "What's this pouch for?")
                    chatNpc(
                        neutral,
                        "It is for collecting natures bounty, once it contains the blossomed " +
                            "items of the swamp, it will make the Ghasts appear and you can then " +
                            "attack them.",
                    )
                }
                3 -> {
                    chatPlayer(quiz, "What can I do with this sickle?")
                    chatNpc(
                        neutral,
                        "You may use it wisely within the area of Mort Myre to affect natures " +
                            "balance and bring forth a bounty of natures harvest. Once collected " +
                            "into the druid pouch will the Ghast be apparent.",
                    )
                }
                4 -> {
                    chatPlayer(neutral, "I've lost my sickle!")
                    chatNpc(
                        neutral,
                        "If you should lose the blessed sickle, simply bring another to my altar " +
                            "of nature and refresh it in the grotto waters.",
                    )
                }
                else -> {
                    chatPlayer(neutral, "Ok thanks.")
                    return
                }
            }
        }
    }

    private suspend fun Dialogue.farewell(spirit: Npc) {
        chatNpc(
            neutral,
            "Hello again my friend, have you defeated three Ghasts as I asked you?",
        )
        chatPlayer(neutral, "Yes, I've killed all three and their spirits have been released!")
        chatNpc(
            neutral,
            "Many thanks my friend, you have completed your quest! I can now change this place " +
                "into a holy sanctuary! And forever will it now be an Altar of Nature!",
        )
        access.ifClose()
        spirit.anim(CASTING)
        delay(2)
        val stars =
            ALTAR_SOURCES.map { source ->
                ProjAnim.fromCoordToCoord(
                    source,
                    spirit.coords,
                    star(),
                    "projanim.nature_spirit_altar",
                )
            }
        stars.forEach(world::projAnim)
        access.soundSynth("synth.spirit_transform_start", delay = 30)
        delay(1)
        world.burst(spirit.coords, List(3) { stars.minOf(ProjAnim::endTime) })
        access.soundSynth("synth.bloom_pears", delay = 30)
        repeat(2) { access.soundSynth("synth.fire_bolt_all", delay = 30) }
        delay(3)
        spirit.anim(CASTING)
        delay(3)
        access.seeAltar()
    }

    private fun ProtectedAccess.seeAltar() {
        if (!quest.quest.completeQuest(this)) {
            return
        }
        mes(BEAUTIFULLY_TENDED)
        telejump(ALTAR_VIEW)
        visits.summon(player, SpiritVisits.NATURE_SPIRIT, BESIDE_ALTAR, FAREWELL_TICKS)
        afterQuestScroll {
            val spirit =
                visits.summon(player, SpiritVisits.NATURE_SPIRIT, BESIDE_ALTAR, FAREWELL_TICKS)
            startDialogue(spirit) {
                chatNpc(
                    neutral,
                    "Welcome to my Altar to Nature! Farewell my friend, and keep those Ghasts at bay!",
                )
            }
        }
    }

    private suspend fun ProtectedAccess.dipSickle(slot: Int) {
        arriveDelay()
        if (!quest.hasReached(player, SICKLE_BLESSED)) {
            mes("Nothing interesting happens.")
            return
        }
        // UNVERIFIED: only the blessing of the first sickle is recorded.
        if (blessSickle(slot)) {
            anim("seq.human_pickupfloor")
            soundSynth("synth.prayer_recharge")
            objbox(BLESSED_SICKLE, "Your sickle has been blessed!")
        }
    }

    private suspend fun ProtectedAccess.pray() {
        arriveDelay()
        if (player.prayerLvl >= player.basePrayerLvl + PRAYER_BOOST) {
            mes("You already have full Prayer Points.")
            return
        }
        anim("seq.human_pray")
        soundSynth("synth.prayer_recharge")
        statRestore("stat.prayer")
        statBoost("stat.prayer", constant = PRAYER_BOOST, percent = 0)
        spam("You recharge your Prayer Points.")
    }

    private companion object {
        const val GROTTO = "loc.druidic_spirit_grotto"
        const val ALTAR = "loc.druidic_spirit_grotto_naturealtar"

        const val BEAUTIFULLY_TENDED = "You see a beautifully tended small grotto area."

        const val WEST_WALL = 3432
        const val EAST_WALL = 3450
        const val SOUTH_WALL = 9728
        const val NORTH_WALL = 9748

        val ENTRANCE = CoordGrid(3442, 9734)
        val OUTSIDE = CoordGrid(3440, 3337)
        val ALTAR_VIEW = CoordGrid(3442, 9739, 1)
        val BESIDE_ALTAR = CoordGrid(3441, 9738, 1)

        const val VISIT_TICKS = 200
        const val FAREWELL_TICKS = 5
        const val PRAYER_BOOST = 2

        val TRANSFORMATION_SOURCES =
            listOf(
                CoordGrid(3444, 9742),
                CoordGrid(3444, 9738),
                CoordGrid(3444, 9736),
                CoordGrid(3438, 9742),
                CoordGrid(3439, 9736),
                CoordGrid(3439, 9738),
                CoordGrid(3442, 9735),
            )
        val WATER_TILES =
            listOf(
                CoordGrid(3441, 9741),
                CoordGrid(3442, 9741),
                CoordGrid(3441, 9740),
                CoordGrid(3442, 9740),
            )
        val ALTAR_SOURCES =
            listOf(CoordGrid(3444, 9742), CoordGrid(3442, 9737), CoordGrid(3438, 9742))
    }
}
