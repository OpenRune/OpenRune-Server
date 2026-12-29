package org.rsmod.content.quest.area.asgarnia.icemountain

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.content.quest.manager.afterQuestScroll
import org.rsmod.content.quest.manager.questScrollClosesFade
import org.rsmod.game.entity.NpcList
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.map.Direction
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.map.CoordGrid

/** Looting Willow's bag, meeting Ramarno and finishing the quest. */
class BimAftermathScene
@Inject
constructor(
    private val scenes: BimScenes,
    private val quest: BelowIceMountain,
    private val npcList: NpcList,
) {
    suspend fun play(access: ProtectedAccess) {
        with(access) {
            val set = scenes[player] ?: openLooted() ?: return
            with(set) {
                perform(scenes) {
                    fadeOut()
                    delay(2)
                    emptyBox()
                    delay(3)
                    lootBag(set)
                    meetRamarno(set)
                    emptyBox()
                    delay(3)
                    fadeOut()
                    delay(2)
                    leave(scenes, BimRuins.BAG)
                    delay(3)
                }
            }
            complete(this)
        }
    }

    /** Pays out, or leaves the bag to be searched again if the reward does not fit. */
    fun complete(access: ProtectedAccess) {
        with(access) {
            fadeIn()
            ifCloseChat()
            val rewarded =
                quest.complete(access) {
                    player.bimClaimedReward = 1
                    player.questScrollClosesFade = true
                    afterQuestScroll { greetRamarno() }
                }
            if (!rewarded) {
                closeFadeOverlayNow()
                mes(NO_ROOM_FOR_REWARD)
            }
        }
    }

    /** A replay from the door starts from a chamber whose pillars have already come down. */
    private fun ProtectedAccess.openLooted(): BimSet? {
        val set = scenes.open(player, BimRuins.INTERIOR, BimRuins.OUTSIDE) ?: return null
        set.sealChamber()
        set.raisePillars(BimRuins.PILLAR_BROKEN)
        return set
    }

    private suspend fun ProtectedAccess.lootBag(set: BimSet) =
        with(set) {
            hideHud()
            playRuinsMusic()
            enter(CoordGrid(2952, 5773), facing = CoordGrid(2952, 5774))
            delay(1)
            place("loc.bim_exit_cutscene", BimRuins.EXIT, LocAngle.East)
            cut(BimCamera(CoordGrid(2957, 5777), 450, CoordGrid(2952, 5773), 300))
            fadeIn()
            delay(2)
            startDialogue {
                chatPlayer(
                    neutral,
                    "That monster showed up at the perfect time. I would have been toast if " +
                        "Willow and her gang had their chance to attack.",
                )
                chatPlayer(
                    neutral,
                    "Speaking of which, maybe they left something behind I can salvage some kind " +
                        "of reward from.",
                )
                face(BimRuins.BAG)
                emptyBox()
                delay(1)
                anim("seq.emote_think")
                delay(1)
                chatPlayer(
                    quiz,
                    "Looks like Willow left a bag behind. Maybe there's something in it I could " +
                        "take.",
                )
            }
            emptyBox()
            travel(MoveSpeed.Walk, listOf(CoordGrid(2951, 5772), BESIDE_BAG))
            moveCamera(CoordGrid(2955, 5772), height = 450, rate = 2)
            lookCamera(BESIDE_BAG, height = 300, rate = 2)
            delay(5)
            face(BimRuins.BAG)
            delay(1)
            say("Hmm...")
            anim("seq.generic_look_and_search")
            mesbox("You rummage through Willow's bag...")
            emptyBox()
            anim("seq.human_pickupfloor")
            delay(2)
            objbox("obj.coins_1000", "You find a pile of coins!")
            startDialogue { chatPlayer(happy, "Those will do nicely!") }
        }

    private suspend fun ProtectedAccess.meetRamarno(set: BimSet) =
        with(set) {
            emptyBox()
            clear(BimRuins.DOOR_LEFT)
            place("loc.bim_ruins_door_open_left", BimRuins.DOOR_LEFT)
            place("loc.bim_ruins_door_open_right", BimRuins.DOOR_RIGHT)
            soundSynth("synth.gate_open")
            soundSynth("synth.bim_dungeon_door_open")
            shake(15)
            delay(3)
            camReset()
            cut(BimCamera(CoordGrid(2955, 5772), 450, BESIDE_BAG, 300))
            startDialogue {
                chatPlayer(
                    worried,
                    "What was that noise? Please don't be another rock monster...",
                )
                face(BimRuins.GUARDIAN_POST)
                cast(RAMARNO, BimRuins.GUARDIAN_POST, direction = Direction.South)
                delay(1)
                chatPlayer(shocked, "What the!")
                emptyBox()
                moveCamera(CoordGrid(2955, 5772), height = 450, rate = 2)
                lookCamera(BimRuins.GUARDIAN_POST, height = 250, rate = 5)
                delay(4)
                chatNpcSpecific("Ramarno", RAMARNO, shocked, "Bless my beard...")
            }
        }

    private suspend fun ProtectedAccess.greetRamarno() {
        val ramarno =
            npcList.firstOrNull { it.isType(RAMARNO_HALL) && it.isWithinDistance(player, 12) }
        if (ramarno == null || player.bimRamarnoIntro != BimRamarno.AT_ENTRANCE) {
            return
        }
        playerWalk(BESIDE_RAMARNO)
        startDialogue(ramarno) { ramarnoEntrance() }
    }

    private companion object {
        // UNVERIFIED: refusal wording and message type (guess)
        const val NO_ROOM_FOR_REWARD =
            "You don't have enough room for the coins. Make some room, then investigate the bag " +
                "again."
        const val RAMARNO = "npc.bim_camzodaal_ramarno_cutscene"
        const val RAMARNO_HALL = "npc.camdozaal_ramarno_entrance_multi"

        val BESIDE_BAG = CoordGrid(2951, 5769)
        val BESIDE_RAMARNO = CoordGrid(2951, 5778)
    }
}
