package org.rsmod.content.other.diaries

import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.dataformat.toml.TomlFactory
import com.fasterxml.jackson.module.kotlin.readValue
import com.fasterxml.jackson.module.kotlin.registerKotlinModule

enum class DiaryTrigger {
    @JsonProperty("activity") Activity,

    @JsonProperty("alchemy") Alchemy,

    @JsonProperty("burn") Burn,

    @JsonProperty("buy") Buy,

    @JsonProperty("check_health") CheckHealth,

    @JsonProperty("consume") Consume,

    @JsonProperty("emote") Emote,

    @JsonProperty("enter") Enter,

    @JsonProperty("equip") Equip,

    @JsonProperty("harvest") Harvest,

    @JsonProperty("interact") Interact,

    @JsonProperty("kill") Kill,

    @JsonProperty("obtain") Obtain,

    @JsonProperty("offer") Offer,

    @JsonProperty("pickpocket") Pickpocket,

    @JsonProperty("plant") Plant,

    @JsonProperty("product") Product,

    @JsonProperty("spell") Spell,

    @JsonProperty("steal") Steal,
}

class DiaryToml(
    val id: Int,
    val name: String,
    val started: String,
    val taskmaster: String,
    val tier: List<TierToml>,
)

class TierToml(
    val name: String,
    val count: String,
    val complete: String,
    val completeValue: Int = 1,
    val claimed: String,
    val reward: String,
    val lamp: String,
    val task: List<TaskToml>,
)

/**
 * One listed task. Done state is [bit] of [varp], or [varbit] reaching [goal]. One with no [step]
 * is listed in the journal but nothing watches for it yet. [anyStep] tasks finish on the first of
 * their steps rather than needing them all.
 */
class TaskToml(
    val text: String,
    val varp: String? = null,
    val bit: Int = 0,
    val varbit: String? = null,
    val goal: Int = 1,
    val ordered: Boolean = false,
    val anyStep: Boolean = false,
    val step: List<StepToml> = emptyList(),
)

/**
 * What has to happen for a step to count.
 *
 * @param box `[x1, z1, x2, z2]` ranges, with an optional level, the player must be in. Npc and loc
 *   steps also accept the target standing in one.
 * @param leaves the player must have ended up outside [box], having used something inside it.
 * @param amount how many must be made or gained in one action.
 * @param count how many in total, kept in [counter], or in the task's own varbit without one.
 * @param activity which `PlayerActivityEvent`s count, such as `fairy_ring:DIS`. Tasks that name a
 *   way of travelling use this; being in the right place is not enough.
 * @param wearing groups of interchangeable items; one of every group must be worn.
 */
class StepToml(
    val trigger: DiaryTrigger,
    val obj: List<String> = emptyList(),
    val loc: List<String> = emptyList(),
    val npcName: List<String> = emptyList(),
    val category: String? = null,
    val option: Int? = null,
    val box: List<List<Int>> = emptyList(),
    val leaves: Boolean = false,
    val amount: Int = 1,
    val count: Int = 1,
    val counter: String? = null,
    val wearing: List<List<String>> = emptyList(),
    val `var`: String? = null,
    val atLeast: Int? = null,
    val exactly: Int? = null,
    val stat: String? = null,
    val level: Int = 1,
    val skill: String? = null,
    val emote: String? = null,
    val activity: List<String> = emptyList(),
    val high: Boolean? = null,
    val bow: Boolean = false,
)

class LampToml(val obj: String, val xp: Int, val level: Int)

object DiaryFiles {
    private class LampsToml(val lamp: List<LampToml>)

    private val FILES =
        listOf(
            "karamja.toml",
            "ardougne.toml",
            "falador.toml",
            "fremennik.toml",
            "kandarin.toml",
            "desert.toml",
            "lumbridge.toml",
            "morytania.toml",
            "varrock.toml",
            "wilderness.toml",
            "western.toml",
            "kourend.toml",
        )

    private val MAPPER =
        ObjectMapper(TomlFactory())
            .registerKotlinModule()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)

    fun diaries(): List<DiaryToml> = FILES.map { MAPPER.readValue(read(it)) }

    fun lamps(): List<LampToml> = MAPPER.readValue<LampsToml>(read("lamps.toml")).lamp

    private fun read(file: String): String =
        checkNotNull(DiaryFiles::class.java.getResource("/diaries/$file")) { "Missing: $file" }
            .readText()
}
