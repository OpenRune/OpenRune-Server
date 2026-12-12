package org.rsmod.content.quest.area.morytania.priestinperil

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.MesAnimType
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.rsmod.api.instances.InstanceAccess
import org.rsmod.api.instances.InstanceArea
import org.rsmod.api.instances.InstanceManager
import org.rsmod.api.instances.InstanceNpc
import org.rsmod.api.instances.InstanceSpec
import org.rsmod.api.instances.RegionLocal
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.vars.VarPlayerIntMapSetter
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApNpcT
import org.rsmod.api.script.onEvent
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.script.onOpLoc2
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.spells.MagicSpellRegistry
import org.rsmod.api.table.PriestPerilMonumentsRow
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.BLESSED_WATER
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.CELL_DREZEL
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.CELL_UNLOCKED
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.COFFIN_SEALED
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.COMPLETE
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.DOG_KILLED
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.DOG_REQUESTED
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.EMPTY_BUCKET
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.GOLDEN_KEY
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.HUNT_ALL
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.IRON_KEY
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.MAUSOLEUM_DREZEL
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.MEET_UNDERGROUND
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.MET_DREZEL
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.MONK_HUNT
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.MURKY_WATER
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.RETURNED_TO_FAKE_DREZEL
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.ROALD_ANGRY
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.STARTED
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.TRIED_FAKE_KEY
import org.rsmod.content.quest.area.morytania.priestinperil.PriestInPeril.Companion.ZOOM
import org.rsmod.content.quest.manager.menu
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.game.loc.LocAngle
import org.rsmod.game.loc.LocShape
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

@Singleton
class PriestInPerilTravel
@Inject
constructor(
    private val priest: PriestInPeril,
    private val instances: InstanceManager,
    private val locs: LocRepository,
    private val npcs: NpcRepository,
    private val world: WorldRepository,
    private val spells: MagicSpellRegistry,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1(TEMPLE_DOOR_LEFT) { templeDoor() }
        onOpLoc1(TEMPLE_DOOR_RIGHT) { templeDoor() }
        onOpLoc1(MAUSOLEUM_GATE) { mausoleumGate(it.loc) }
        onOpLoc1(BARRIER_GATE) { barrierGate(it.loc) }
        onOpLoc1(CELL_GATE) { cellGate(it.loc) }
        onOpLocU(CELL_GATE) { useOnCellGate(it.loc, it.objType.internalName) }
        onOpLoc1(WELL) {
            arriveDelay()
            mesbox(
                "You look down the well and see the water of the River Salve moving slowly along."
            )
        }
        onOpLocU(WELL) { useOnWell(it.objType.internalName) }
        onOpLoc1(COFFIN) { openCoffin() }
        onOpLocU(COFFIN) { useOnCoffin(it.objType.internalName) }
        onOpLoc1(BARRIER) { passBarrier() }
        onOpLoc1(EAST_TRAPDOOR) { swapEastTrapdoor(it.loc, EAST_TRAPDOOR_OPEN, TRAPDOOR_SYNTH) }
        onOpLoc2(EAST_TRAPDOOR_OPEN) { swapEastTrapdoor(it.loc, EAST_TRAPDOOR, CLOSE_SYNTH) }
        for (monument in PriestPerilMonumentsRow.all()) {
            val loc = monument.loc
            onOpLoc1(loc) { studyMonument(monument) }
            onOpLoc2(loc) { takeFromMonument(monument) }
            onOpLocU(loc) { useOnMonument(monument, it.objType.internalName) }
        }
        val guardian = checkNotNull(ServerCacheManager.getNpc(GUARDIAN_NPC.asRSCM(RSCMType.NPC)))
        onEvent<NpcStateEvents.Spawn>(guardian.id.toLong()) { npc.vars[IMMUNE_MAGIC] = 1 }
        val visibleGuardian =
            checkNotNull(ServerCacheManager.getNpc(GUARDIAN_MODEL.asRSCM(RSCMType.NPC)))
        for (spell in spells.combatSpells()) {
            onApNpcT(visibleGuardian, spell.component) { mes(SPELL_IMMUNE_MESSAGE) }
        }
    }

    fun isGuardianInstance(player: Player): Boolean =
        instances.sessionForPlayer(player)?.key == GUARDIAN_INSTANCE

    /** Takes over the mausoleum trapdoor; other trapdoors of the same type return false. */
    suspend fun enterTrapdoor(access: ProtectedAccess, loc: BoundLocInfo): Boolean {
        if (loc.coords != TRAPDOOR) return false
        with(access) {
            arriveDelay()
            if (priest.stage(player) != DOG_REQUESTED) {
                spam("You climb down through the trapdoor...")
                anim(CLIMB_DOWN_SEQ)
                delay(1)
                telejump(DUNGEON_ENTRY)
                return true
            }
            anim(CLIMB_DOWN_SEQ)
            delay(1)
            val area =
                InstanceArea.copyRegions(
                    regionIds = listOf(MAUSOLEUM_REGION),
                    enterCoord =
                        RegionLocal(
                            DUNGEON_ENTRY.level,
                            DUNGEON_ENTRY.mx,
                            DUNGEON_ENTRY.mz,
                            DUNGEON_ENTRY.lx,
                            DUNGEON_ENTRY.lz,
                        ),
                    exitCoord = SURFACE_ENTRY,
                    npcSpawns = listOf(InstanceNpc(GUARDIAN_NPC, GUARDIAN_SPAWN)),
                )
            val spec =
                InstanceSpec(
                    fee = 0,
                    maxPlayers = 1,
                    reclaimTicks = INSTANCE_TICKS,
                    graceTicks = INSTANCE_TICKS,
                    destroyWhenEmpty = true,
                    area = area,
                    settingsRowId = -1,
                )
            val result =
                instances.create(player, GUARDIAN_INSTANCE, spec, InstanceAccess.Private, mapClock)
            if (result is InstanceManager.Result.Created) {
                telejump(result.enter)
                instances.finalizeEntry(player, result.session, mapClock)
            } else {
                telejump(DUNGEON_ENTRY)
            }
        }
        return true
    }

    suspend fun leaveDungeon(access: ProtectedAccess, loc: BoundLocInfo): Boolean {
        val session = instances.sessionForPlayer(access.player) ?: return false
        if (session.key != GUARDIAN_INSTANCE) return false
        with(access) {
            arriveDelay()
            anim(CLIMB_UP_SEQ)
            delay(1)
            telejump(instances.leave(player, session, mapClock))
        }
        return true
    }

    private suspend fun ProtectedAccess.templeDoor() {
        arriveDelay()
        val outside = coords.x <= TEMPLE_DOOR_X
        if (!outside || priest.canEnterTemple(player)) {
            openTempleDoor(outside)
            return
        }
        faceSquare(coords.translateX(1))
        soundSynth(KNOCK_SYNTH)
        mesbox("You knock at the door...")
        startDialogue {
            when (priest.stage(player)) {
                STARTED -> templeVoicesFirstVisit()
                DOG_REQUESTED -> templeVoicesWaiting()
                DOG_KILLED -> templeVoicesDogKilled()
                else -> mesbox("Doesn't seem like anyone's home.")
            }
        }
    }

    private suspend fun ProtectedAccess.openTempleDoor(outside: Boolean) {
        for (z in TEMPLE_DOOR_ZS) {
            val leaf = locs.findExact(CoordGrid(TEMPLE_DOOR_X, z, 0), LocShape.WallStraight)
            if (leaf != null) {
                locs.add(leaf.coords, INVISIBLE_WALL, DOOR_OPEN_TICKS, leaf.angle, leaf.shape)
            }
        }
        locs.add(
            CoordGrid(TEMPLE_DOOR_X + 1, TEMPLE_DOOR_ZS[0], 0),
            "loc.inactivetempledoorr",
            DOOR_OPEN_TICKS,
            LocAngle.South,
            LocShape.WallStraight,
        )
        locs.add(
            CoordGrid(TEMPLE_DOOR_X + 1, TEMPLE_DOOR_ZS[1], 0),
            "loc.inactivetempledoorl",
            DOOR_OPEN_TICKS,
            LocAngle.North,
            LocShape.WallStraight,
        )
        soundSynth(DOOR_SYNTH)
        forcedWalk(coords.translateX(if (outside) 1 else -1), 1)
    }

    private suspend fun Dialogue.templeVoicesFirstVisit() {
        voice(quiz, "Who are you and what do you want?")
        chatPlayer(quiz, "Er...")
        var asked = false
        while (true) {
            val options = buildList {
                add("King Roald sent me to check on Drezel." to DoorOption.Roald)
                add("Hi, I just moved in next door." to DoorOption.NextDoor)
                add("I hear this place is of historic interest." to DoorOption.Historic)
                add("The council sent me to check your pipes." to DoorOption.Pipes)
                add(
                    (if (asked) "Actually, never mind." else "Nothing. Never mind.") to
                        DoorOption.Leave
                )
            }
            when (menu(options)) {
                DoorOption.Roald -> {
                    templeVoicesFavour()
                    return
                }
                DoorOption.NextDoor -> {
                    chatPlayer(happy, "Hi, I just moved in next door.")
                    voice(confused, "What?")
                    chatPlayer(
                        happy,
                        "Yeah, and I was just wondering if I could borrow a cup of coffee?",
                    )
                    voice(angry, "Next door? Coffee? What are you on about? Who are you?")
                }
                DoorOption.Historic -> {
                    chatPlayer(happy, "I hear this place is of historic interest.")
                    voice(confused, "Right... And?")
                    chatPlayer(
                        happy,
                        "Can I come in and have a wander around? Possibly look at some antiques " +
                            "or buy something from your gift shop?",
                    )
                    voice(
                        angry,
                        "Gift shop? What are you on about? This isn't a museum! Clear off!",
                    )
                }
                DoorOption.Pipes -> {
                    chatPlayer(neutral, "The council sent me to check your pipes.")
                    voice(angry, "Pipes? We don't have any pipes! Now get lost!")
                }
                DoorOption.Leave -> {
                    chatPlayer(
                        neutral,
                        if (asked) "Actually, never mind." else "Nothing. Never mind.",
                    )
                    return
                }
            }
            asked = true
        }
    }

    private suspend fun Dialogue.templeVoicesFavour() {
        chatPlayer(happy, "King Roald sent me to check on Drezel.")
        voice(quiz, "Drezel? Right... I, er... Just give me a moment.")
        mesbox("You hear someone moving around followed by what sounds like panicked muttering.")
        voice(neutral, "Okay, he's just coming! Wait a second!")
        leader(happy, "Hello, my name is Drevil.")
        voice(angry, "Drezel!")
        leader(happy, "I mean Drezel. How can I help?")
        chatPlayer(confused, "Er... Is everything okay in there?")
        leader(happy, "Yes, totally fine. Now, what can I do for you?")
        chatPlayer(
            neutral,
            "Well, the King hadn't heard from you for a few days. He sent me to make sure " +
                "everything's okay.",
        )
        leader(confused, "I see... And, uh, what would you do if everything wasn't okay?")
        chatPlayer(confused, "I'm not sure. Ask you what help you need I suppose.")
        leader(neutral, "Ah, good, well, I don't think...")
        voice(neutral, "Hey... The dog!")
        leader(
            happy,
            "Ah, actually there is something I could use some help with. Will you do me a " +
                "favour, adventurer?",
        )
        chatPlayer(confused, "What kind of favour?")
        leader(
            happy,
            "Well, there's this horrible big... dog-like thing that's moved into the mausoleum " +
                "outside. It's causing all kinds of problems. Could you get rid of it for me?",
        )
        chatPlayer(
            confused,
            "I don't know... Something about all this seems a bit suspicious... I think I'd " +
                "better go and check in with the King.",
        )
        leader(
            mesanim(CONCERNED),
            "No, no, there's no need for that. He's a very busy man! Besides, you said yourself " +
                "that he sent you here to help me, right?",
        )
        chatPlayer(confused, "Right...")
        leader(happy, "Then please, deal with that dog for me.")
        priest.quest.setQuestStage(access, DOG_REQUESTED)
        chatPlayer(confused, "Hmm...")
    }

    private suspend fun Dialogue.templeVoicesWaiting() {
        leader(
            quiz,
            "Hello? Is that you again, adventurer? Have you dealt with that dog yet?",
        )
        chatPlayer(confused, "Not yet...")
        leader(happy, "But you're going to, right? For good old Delzig?")
        voice(angry, "Drezel!")
        leader(happy, "Sorry, for good old Drezel, right?")
        chatPlayer(confused, "Hmm...")
    }

    private suspend fun Dialogue.templeVoicesDogKilled() {
        if (vars[RETURNED_TO_FAKE_DREZEL] == 1) {
            leader(
                happy,
                "Is that you, adventurer? Once again, thank you so much for dealing with that " +
                    "dog. It's really... quite something.",
            )
            chatPlayer(confused, "Don't mention it... Now, I guess I'd better report back to the King.")
            return
        }
        leader(quiz, "Is that you, adventurer? Have you dealt with that dog?")
        chatPlayer(confused, "Yes, it's done.")
        leader(happy, "Really? Well... thank you! That's really... quite something.")
        voice(happy, "Ha! Brilliant! Good work, adventurer.")
        chatPlayer(confused, "Don't mention it... Is there anything else you need?")
        leader(
            happy,
            "I think it's safe to say that you've done more than enough, adventurer.",
        )
        VarPlayerIntMapSetter.set(player, RETURNED_TO_FAKE_DREZEL, 1)
        chatPlayer(confused, "Okay... I guess I'd better go and let the King know.")
    }

    private suspend fun Dialogue.voice(mesanim: MesAnimType, text: String) =
        chatNpcSpecific(VOICE, VOICE_NPC, mesanim, text)

    private suspend fun Dialogue.leader(mesanim: MesAnimType, text: String) =
        chatNpcSpecific(VOICE_2, LEADER_NPC, mesanim, text)

    private suspend fun ProtectedAccess.mausoleumGate(gate: BoundLocInfo) {
        arriveDelay()
        val inside = coords.z < gate.coords.z
        if (!inside && !canOpenMausoleumGate(player)) {
            soundSynth(LOCKED_SYNTH)
            mesbox("The gate is securely locked.")
            return
        }
        swingThrough(gate, MAUSOLEUM_GATE_LEAF, GATE_SYNTH)
    }

    private fun canOpenMausoleumGate(player: Player): Boolean {
        if (isGuardianInstance(player)) return false
        val stage = priest.stage(player)
        if (stage >= CELL_UNLOCKED) return true
        if (stage < ROALD_ANGRY) return priest.canEnterTemple(player)
        return GOLDEN_KEY in player.inv || IRON_KEY in player.inv
    }

    private suspend fun ProtectedAccess.barrierGate(gate: BoundLocInfo) {
        arriveDelay()
        val inside = coords.x > gate.coords.x
        if (!inside && priest.stage(player) < MEET_UNDERGROUND && !priest.canPassBarrier(player)) {
            soundSynth(LOCKED_SYNTH)
            mesbox("The gate is securely locked.")
            return
        }
        swingThrough(gate, MAUSOLEUM_GATE_LEAF, GATE_SYNTH)
    }

    private suspend fun ProtectedAccess.cellGate(gate: BoundLocInfo) {
        arriveDelay()
        val inside = coords.x > gate.coords.x
        val stage = priest.stage(player)
        if (inside || stage >= CELL_UNLOCKED || priest.canEnterTemple(player) && stage < ROALD_ANGRY) {
            swingThrough(gate, CELL_GATE_LEAF, CELL_SYNTH)
            return
        }
        if (stage == MET_DREZEL && IRON_KEY in inv) {
            unlockCell()
            return
        }
        talkToCellDrezel()
    }

    private suspend fun ProtectedAccess.useOnCellGate(gate: BoundLocInfo, obj: String) {
        arriveDelay()
        val stage = priest.stage(player)
        when {
            obj == GOLDEN_KEY && stage in ROALD_ANGRY..MET_DREZEL -> {
                VarPlayerIntMapSetter.set(player, TRIED_FAKE_KEY, 1)
                soundSynth(LOCKED_SYNTH)
                objbox(
                    GOLDEN_KEY,
                    ZOOM,
                    "You try to use the key to unlock the gate. The key is a similar size to the " +
                        "lock, but does not fit.",
                )
                startDialogue {
                    chatPlayer(
                        confused,
                        "Hmm... Why was that monk carrying this key if it's not for this cell?",
                    )
                }
            }
            obj == IRON_KEY && stage == MET_DREZEL -> unlockCell()
            obj == IRON_KEY && stage >= CELL_UNLOCKED -> cellGate(gate)
            else -> mes("Nothing interesting happens.")
        }
    }

    private suspend fun ProtectedAccess.unlockCell() {
        if (invDel(inv, IRON_KEY, 1).failure) return
        priest.quest.setQuestStage(this, CELL_UNLOCKED)
        VarPlayerIntMapSetter.set(player, MONK_HUNT, HUNT_ALL)
        soundSynth(UNLOCK_SYNTH)
        objbox(IRON_KEY, ZOOM, "You use the key to unlock the cell gate.")
        talkToCellDrezel()
    }

    private suspend fun ProtectedAccess.talkToCellDrezel() {
        val drezel = findNpc(CELL_DREZEL) ?: return
        startDialogue(drezel) { with(priest) { cellDrezel(drezel) } }
    }

    private suspend fun ProtectedAccess.swingThrough(gate: BoundLocInfo, leaf: String, synth: String) {
        soundSynth(synth)
        locs.change(gate, INVISIBLE_WALL, DOOR_OPEN_TICKS)
        locs.add(
            gate.coords.leafTile(gate.angle),
            leaf,
            DOOR_OPEN_TICKS,
            gate.angle.turn(1),
            LocShape.WallStraight,
        )
        val across = if (coords == gate.coords) gate.coords.leafTile(gate.angle) else gate.coords
        forcedWalk(across, 1)
    }

    private suspend fun ProtectedAccess.useOnWell(obj: String) {
        arriveDelay()
        if (obj != EMPTY_BUCKET) {
            mes("Nothing interesting happens.")
            return
        }
        if (invReplace(inv, EMPTY_BUCKET, 1, MURKY_WATER).failure) return
        anim(FILL_SEQ)
        soundSynth(FILL_SYNTH)
        objbox(MURKY_WATER, ZOOM, "You fill the bucket from the well.")
    }

    private suspend fun ProtectedAccess.openCoffin() {
        arriveDelay()
        startDialogue {
            if (priest.stage(player) >= COFFIN_SEALED) {
                chatPlayer(
                    confused,
                    "The vampyre should be dealt with. I'd still best not risk it though.",
                )
            } else {
                chatPlayer(
                    confused,
                    "It sounds like there's something alive inside it. I don't think it would be " +
                        "a very good idea to open it...",
                )
            }
        }
    }

    private suspend fun ProtectedAccess.useOnCoffin(obj: String) {
        arriveDelay()
        when {
            obj == BLESSED_WATER && priest.stage(player) == CELL_UNLOCKED -> sealCoffin()
            obj == "obj.bucket_water" ->
                startDialogue {
                    chatPlayer(
                        confused,
                        "I don't think pouring normal water on the coffin is going to help...",
                    )
                }
            obj == MURKY_WATER ->
                startDialogue {
                    chatPlayer(
                        confused,
                        "This water doesn't look particularly holy to me... I think I'd better " +
                            "check with Drezel first.",
                    )
                }
            else -> mes("Nothing interesting happens.")
        }
    }

    private suspend fun ProtectedAccess.sealCoffin() {
        if (invReplace(inv, BLESSED_WATER, 1, EMPTY_BUCKET).failure) return
        priest.quest.setQuestStage(this, COFFIN_SEALED)
        anim(POUR_SEQ)
        for (tile in COFFIN_TILES) {
            spotanimMap(world, COFFIN_SPOTANIM, tile, delay = COFFIN_SPOTANIM_DELAY)
        }
        soundSynth(POUR_SYNTH, delay = POUR_SYNTH_DELAY)
        objbox(BLESSED_WATER, ZOOM, "You pour the blessed water over the coffin...")
    }

    private suspend fun ProtectedAccess.swapEastTrapdoor(
        loc: BoundLocInfo,
        next: String,
        synth: String,
    ) {
        arriveDelay()
        soundSynth(synth)
        locs.change(loc, next, TRAPDOOR_TICKS)
    }

    private suspend fun ProtectedAccess.passBarrier() {
        arriveDelay()
        val stage = priest.stage(player)
        if (priest.canPassBarrier(player)) {
            mes("You pass through the holy barrier.")
            delay(1)
            telejump(MORYTANIA_EXIT)
            return
        }
        if (stage == COMPLETE) {
            val drezel = findNpc(MAUSOLEUM_DREZEL) ?: return
            startDialogue(drezel) { with(priest) { mausoleumDrezel(drezel) } }
            return
        }
        startDialogue {
            chatNpcSpecific(DREZEL, MAUSOLEUM_DREZEL, shocked, "Stop!")
            chatPlayer(quiz, "Can't I go through there?")
            chatNpcSpecific(
                DREZEL,
                MAUSOLEUM_DREZEL,
                angry,
                "No, you cannot! It is taking all of my willpower to hold that barrier in place. " +
                    "You must restore the sanctity of the Salve as soon as possible!",
            )
        }
    }

    private suspend fun ProtectedAccess.studyMonument(monument: PriestPerilMonumentsRow) {
        arriveDelay()
        if (priest.stage(player) >= COMPLETE) {
            mesbox("A monument dedicated to the fallen.")
            return
        }
        ifOpenMainModal(MONUMENT_INTERFACE)
        ifSetText(MONUMENT_TEXT, monument.text)
        ifSetObj(MONUMENT_MODEL, monument.held.internalName, MONUMENT_ZOOM)
    }

    private suspend fun ProtectedAccess.takeFromMonument(monument: PriestPerilMonumentsRow) {
        arriveDelay()
        if (priest.stage(player) >= COMPLETE) {
            mes("It would be wrong to dishonour this monument.")
            return
        }
        mes("You try to take the ${monument.name} from the monument but a holy power stops you!")
        queueHit(delay = 1, type = HitType.Typeless, damage = HOLY_DAMAGE)
    }

    private suspend fun ProtectedAccess.useOnMonument(
        monument: PriestPerilMonumentsRow,
        obj: String,
    ) {
        arriveDelay()
        val held = monument.held.internalName
        val swaps = monument.swap.map { it.internalName }
        when (obj) {
            in swaps -> {
                if (invReplace(inv, obj, 1, held).failure) return
                anim(SWAP_SEQ)
                soundSynth(SWAP_SYNTH)
                doubleobjbox(obj, ZOOM, held, ZOOM, monument.swapMessage)
            }
            held -> startDialogue { chatPlayer(neutral, monument.keepLine) }
            else -> mes("Nothing interesting happens.")
        }
    }

    private fun ProtectedAccess.findNpc(type: String): Npc? =
        npcs.findAll(ZoneKey.from(coords), 1).firstOrNull { it.isType(type) }

    private fun CoordGrid.leafTile(angle: LocAngle): CoordGrid =
        when (angle) {
            LocAngle.West -> translateX(-1)
            LocAngle.North -> translateZ(1)
            LocAngle.East -> translateX(1)
            LocAngle.South -> translateZ(-1)
        }

    private enum class DoorOption {
        Roald,
        NextDoor,
        Historic,
        Pipes,
        Leave,
    }

    companion object {
        const val GUARDIAN_INSTANCE = "quest_priestinperil_guardian"
        const val SPELL_IMMUNE_MESSAGE = "Your spells do not seem to affect it."
        const val GUARDIAN_NPC = "npc.priestperilguarddog"

        private val TRAPDOOR = CoordGrid(3405, 3507, 0)
        val SURFACE_ENTRY = CoordGrid(3405, 3506, 0)
        private val DUNGEON_ENTRY = CoordGrid(3405, 9906, 0)
        private val GUARDIAN_SPAWN = CoordGrid(3405, 9900, 0)
        private val MORYTANIA_EXIT = CoordGrid(3423, 3485, 0)
        private val COFFIN_TILES = listOf(CoordGrid(3413, 3486, 2), CoordGrid(3413, 3487, 2))
        private val TEMPLE_DOOR_ZS = listOf(3488, 3489)
        private const val TEMPLE_DOOR_X = 3408
        private const val MAUSOLEUM_REGION = (53 shl 8) or 154
        private const val INSTANCE_TICKS = 100

        private const val TEMPLE_DOOR_LEFT = "loc.priestperiltempledoorl"
        private const val TEMPLE_DOOR_RIGHT = "loc.priestperiltempledoorr"
        private const val MAUSOLEUM_GATE = "loc.pip_underground_door1"
        private const val BARRIER_GATE = "loc.pip_underground_door2"
        private const val MAUSOLEUM_GATE_LEAF = "loc.inacpip_underground_door"
        private const val CELL_GATE = "loc.pip_prisondoor"
        private const val CELL_GATE_LEAF = "loc.inactive_pipprisondoor"
        private const val WELL = "loc.priestperil_well"
        private const val COFFIN = "loc.priestperil_coffin_noanim"
        private const val BARRIER = "loc.pip_underground_wall_side_withportal"
        private const val EAST_TRAPDOOR = "loc.pipeastsidetrapdoor"
        private const val EAST_TRAPDOOR_OPEN = "loc.pipeastsidetrapdoor_open"
        private const val TRAPDOOR_TICKS = 500
        private const val INVISIBLE_WALL = "loc.inviswall"
        private const val DOOR_OPEN_TICKS = 2

        private const val MONUMENT_INTERFACE = "interface.priestperil_gravemonument"
        private const val MONUMENT_TEXT = "component.priestperil_gravemonument:monumenttext"
        private const val MONUMENT_MODEL = "component.priestperil_gravemonument:monumentmodel"
        private const val MONUMENT_ZOOM = 250
        private const val HOLY_DAMAGE = 1

        private const val VOICE = "Mysterious Voice"
        private const val VOICE_2 = "Mysterious Voice 2"
        private const val VOICE_NPC = "npc.priestperilevilmonk1"
        private const val LEADER_NPC = "npc.priestperilevilmonk3"
        private const val DREZEL = "Drezel"
        private const val CONCERNED = "mesanim.priest_peril_concerned"
        private const val GUARDIAN_MODEL = "npc.priestperil_guardian_model"
        private const val IMMUNE_MAGIC = "varn.immune_magic"

        private const val CLIMB_DOWN_SEQ = "seq.human_pickupfloor"
        private const val CLIMB_UP_SEQ = "seq.human_climbing"
        private const val FILL_SEQ = "seq.human_pickuptable"
        private const val POUR_SEQ = "seq.throw_bucketofwater"
        private const val SWAP_SEQ = "seq.human_opencupboard"
        private const val COFFIN_SPOTANIM = "spotanim.priestperil_coffin_spell"
        private const val COFFIN_SPOTANIM_DELAY = 34
        private const val POUR_SYNTH_DELAY = 30

        private const val KNOCK_SYNTH = "synth.knock_knock"
        private const val DOOR_SYNTH = "synth.door_open"
        private const val TRAPDOOR_SYNTH = "synth.trapdoor_open"
        private const val CLOSE_SYNTH = "synth.trapdoor_close"
        private const val GATE_SYNTH = "synth.grate_open"
        private const val CELL_SYNTH = "synth.iron_door_open"
        private const val LOCKED_SYNTH = "synth.locked"
        private const val UNLOCK_SYNTH = "synth.unlock"
        private const val FILL_SYNTH = "synth.well_fill"
        private const val POUR_SYNTH = "synth.holy_water_pour"
        private const val SWAP_SYNTH = "synth.pick2"
    }
}
