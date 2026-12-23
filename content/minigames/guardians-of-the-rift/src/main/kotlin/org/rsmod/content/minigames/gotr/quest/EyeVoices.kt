package org.rsmod.content.minigames.gotr.quest

import dev.openrune.types.MesAnimType
import org.rsmod.api.player.dialogue.Dialogue

internal suspend fun Dialogue.persten(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("Wizard Persten", "npc.tote_persten_cutscene", mesanim, text)

internal suspend fun Dialogue.tamara(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("Apprentice Tamara", "npc.tote_tamara_cutscene", mesanim, text)

internal suspend fun Dialogue.cordelia(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("Apprentice Cordelia", "npc.tote_cordelia_cutscene", mesanim, text)

internal suspend fun Dialogue.felix(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("Apprentice Felix", "npc.tote_felix_cutscene", mesanim, text)

internal suspend fun Dialogue.traiborn(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("Wizard Traiborn", "npc.tote_traiborn_cutscene", mesanim, text)

internal suspend fun Dialogue.sedridor(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("Archmage Sedridor", "npc.tote_sedridor_cutscene", mesanim, text)

internal suspend fun Dialogue.greatGuardian(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("The Great Guardian", "npc.tote_great_guardian_noop", mesanim, text)

internal suspend fun Dialogue.zachariah(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("Zachariah", "npc.tote_voice_1", mesanim, text)

internal suspend fun Dialogue.aliya(mesanim: MesAnimType, text: String) =
    chatNpcSpecific("Aliya", "npc.tote_voice_2", mesanim, text)
