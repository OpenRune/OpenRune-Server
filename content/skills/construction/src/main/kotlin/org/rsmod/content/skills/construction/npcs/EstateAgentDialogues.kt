package org.rsmod.content.skills.construction.npcs

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.aconverted.EnumHelper
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.baseConstructionLvl
import org.rsmod.api.script.onOpNpc1
import org.rsmod.api.script.onOpNpc3
import org.rsmod.api.script.onOpNpc4
import org.rsmod.api.table.construction.ConstructionHouseLocationRow
import org.rsmod.api.table.construction.ConstructionHouseStyleRow
import org.rsmod.content.skills.construction.PohDefinitions
import org.rsmod.content.skills.construction.PohDefinitions.GARDEN_ROOM_TYPE
import org.rsmod.content.skills.construction.PohInstance.Companion.GRID_CENTER
import org.rsmod.content.skills.construction.PohInstance.Companion.hasAnyRoom
import org.rsmod.content.skills.construction.PohInstance.Companion.setRoomGrid
import org.rsmod.content.skills.construction.PohVars.pohHouseLocation
import org.rsmod.content.skills.construction.PohVars.pohHouseStyle
import org.rsmod.game.entity.Npc
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class EstateAgentDialogues : PluginScript() {

    override fun ScriptContext.startup() {
        onOpNpc1("npc.poh_estate_agent") { startDialogue(it.npc) }
        onOpNpc3("npc.poh_estate_agent") { startRelocation(it.npc) }
        onOpNpc4("npc.poh_estate_agent") { startRedecoration(it.npc) }
    }

    private suspend fun ProtectedAccess.startDialogue(npc: Npc) {
        startDialogue(npc) { estateAgentDialogue() }
    }

    private suspend fun ProtectedAccess.startRelocation(npc: Npc) {
        startDialogue(npc) {
            chatPlayer(happy, "Can you move my house please?")
            chatNpc(neutral, "Where would you like it moved to?")
            houseRelocationMenu()
        }
    }

    private suspend fun ProtectedAccess.startRedecoration(npc: Npc) {
        startDialogue(npc) {
            chatPlayer(neutral, "Can you redecorate my house please?")
            chatNpc(
                neutral,
                "My magic can rebuild the house in a completely new style! What style would you like?",
            )
            houseStyleMenu()
        }
    }

    private suspend fun Dialogue.estateAgentDialogue() {
        val ownsHouse = hasAnyRoom(player)
        val capeOption =
            if (player.baseConstructionLvl >= 99) {
                "Can you sell me a Skillcape of Construction?"
            } else {
                "Tell me about that skillcape you're wearing."
            }

        chatNpc(neutral, "Hello. Welcome to the Gielinor Housing Agency! What can I do for you?")
        if (!ownsHouse) {
            when (
                choice2(
                    "How can I get a house?",
                    1,
                    "Tell me about houses!",
                    2,
                )
            ) {
                1 -> buyHouse()
                2 -> tellMeAboutHouses()
            }
        } else {
            when (
                choice5(
                    "Can you move my house please?",
                    1,
                    "Can you redecorate my house please?",
                    2,
                    "Could I have a Construction guidebook?",
                    3,
                    "Tell me about houses!",
                    4,
                    capeOption,
                    5,
                )
            ) {
                1 -> moveHouse()
                2 -> redecorateHouse()
                3 -> constructionGuideBook()
                4 -> tellMeAboutHouses()
                5 -> capeOptionDialogue(capeOption)
            }
        }
    }

    private suspend fun Dialogue.buyHouse() {
        chatPlayer(quiz, "How can I get a house?")
        chatNpc(
            neutral,
            "I can sell you a starting house in Rimmington for 1000 coins. As you increase your construction skill you will be able to have your house moved to other areas and redecorated in other styles.",
        )
        chatNpc(quiz, "Do you want to buy a starter house?")
        when (
            choice2(
                "Yes please!",
                1,
                "No thanks",
                2,
            )
        ) {
            1 -> {
                chatPlayer(happy, "Yes please!")
                completePurchase()
            }
            2 -> chatPlayer(neutral, "No thanks.")
        }
    }

    private suspend fun Dialogue.completePurchase() {
        if (access.inv.count("obj.coins") < HOUSE_COST) {
            chatNpc(neutral, "Well come back when you have it then.")
            return
        }

        val coinDel = access.invDel(access.inv, "obj.coins", count = HOUSE_COST, strict = true)
        if (coinDel.failure) {
            chatNpc(neutral, "Well come back when you have it then.")
            return
        }

        val garden = PohDefinitions.roomsByRoomType[GARDEN_ROOM_TYPE]
        if (garden == null) {
            access.invAdd(access.inv, "obj.coins", HOUSE_COST)
            chatNpc(sad, "Something went wrong. Please try again later.")
            return
        }

        with(access) {
            pohHouseLocation = STARTER_LOCATION
            pohHouseStyle = STARTER_STYLE
        }
        setRoomGrid(player, GRID_CENTER, GRID_CENTER, 1, garden.roomType, 0)

        chatNpc(
            neutral,
            "Thank you. Go through the Rimmington house portal and you will find your house ready for you to start building in it.",
        )
        chatNpc(
            neutral,
            "This book will help you to start building your house.",
        )
        if (access.inv.freeSpace() >= 1) {
            access.invAdd(access.inv, "obj.poh_guide_book", 1)
        }
    }

    private suspend fun Dialogue.moveHouse() {
        chatPlayer(happy, "Can you move my house please?")
        chatNpc(neutral, "Where would you like it moved to?")
        houseRelocationMenu()
    }

    /**
     * One list rather than the paged chat menus: the live game sends `[clientscript,menu]` with
     * every area at once, sorted by price, and resumes on a zero-based index into it.
     */
    private suspend fun Dialogue.houseRelocationMenu() {
        val areas = ConstructionHouseLocationRow.all().sortedBy { it.menuOrder }
        val labels = areas.map { "${locationName(it.locationId)} (${formatCoins(it.cost)})" }
        val picked = areas.getOrNull(access.menu("Select a New Location", hotkeys = true, labels))
        if (picked == null) return
        val name = locationName(picked.locationId)
        if (with(access) { pohHouseLocation } == picked.locationId) {
            chatNpc(neutral, "Your house is already in $name.")
            return
        }
        chatPlayer(happy, "To $name please!")
        if (access.inv.count("obj.coins") < picked.cost) {
            chatNpc(neutral, "You don't have enough coins for that.")
            return
        }
        if (access.invDel(access.inv, "obj.coins", count = picked.cost, strict = true).failure) {
            chatNpc(neutral, "You don't have enough coins for that.")
            return
        }
        with(access) { pohHouseLocation = picked.locationId }
        chatNpc(happy, "Your house has been moved to $name.")
    }

    private suspend fun Dialogue.redecorateHouse() {
        chatPlayer(neutral, "Can you redecorate my house please?")
        chatNpc(
            neutral,
            "My magic can rebuild the house in a completely new style! What style would you like?",
        )
        houseStyleMenu()
    }

    private suspend fun Dialogue.houseStyleMenu() {
        val styles = ConstructionHouseStyleRow.all().sortedBy { it.styleId }
        val labels = styles.map { "${it.name} - ${it.costLabel}" } + "Cancel"
        val index = access.menu("Choose a style:", hotkeys = true, labels)
        val picked = styles.getOrNull(index) ?: return
        applyStyle(picked.styleId)
    }

    private suspend fun Dialogue.applyStyle(styleId: Int) {
        if (styleId < 0) return
        val style = ConstructionHouseStyleRow.all().firstOrNull { it.styleId == styleId }
        if (style == null) {
            chatNpc(sad, "I'm afraid I can't build that style.")
            return
        }
        if (player.baseConstructionLvl < style.levelReq) {
            chatNpc(neutral, "You need a Construction level of ${style.levelReq} to have your house built in that style.")
            return
        }
        if (style.cost > 0) {
            if (access.inv.count("obj.coins") < style.cost) {
                chatNpc(neutral, "That will cost ${style.cost} coins, which you don't have.")
                return
            }
            val coinDel = access.invDel(access.inv, "obj.coins", count = style.cost, strict = true)
            if (coinDel.failure) {
                chatNpc(neutral, "That will cost ${style.cost} coins, which you don't have.")
                return
            }
        }
        with(access) { pohHouseStyle = styleId }
        chatNpc(happy, "Done! Your house has been redecorated.")
    }

    private suspend fun Dialogue.constructionGuideBook() {
        chatPlayer(happy, "Could I have a Construction guide book?")
        chatNpc(happy, "Certainly.")
        if (access.inv.freeSpace() < 1) {
            chatNpc(neutral, "You'll need a free inventory slot before I can hand you the book.")
            return
        }
        val add = access.invAdd(access.inv, "obj.poh_guide_book", 1)
        if (add.failure) {
            chatNpc(neutral, "You'll need a free inventory slot before I can hand you the book.")
        }
    }

    private suspend fun Dialogue.tellMeAboutHouses() {
        chatPlayer(happy, "Tell me about houses!")
        chatNpc(
            happy,
            "It all came out of the wizards' experiments. They found a way to fold space, so that they could pack many acres of land into an area only a foot across.",
        )
        chatNpc(
            happy,
            "They created several folded-space regions across Gielinor. Each one contains hundreds of small plots where people can build houses.",
        )
        chatPlayer(
            neutral,
            "Ah, so that's how everyone can have a house without them cluttering up the world!",
        )
        chatNpc(
            happy,
            "Quite. The wizards didn't want to get bogged down in the business side of things, so they hired me to sell the houses.",
        )
        chatNpc(
            happy,
            "There are various other people across Gielinor who can help you furnish your house.",
        )
        chatNpc(
            happy,
            "You should start by buying planks from a sawmill operator. Sawmills are located in north-east Varrock, the Woodcutting Guild located in south-west Hosidius and north-east Prifddinas.",
        )
    }

    private suspend fun Dialogue.capeOptionDialogue(capeOption: String) {
        chatPlayer(happy, capeOption)
        if (player.baseConstructionLvl < 99) {
            explainConstructionSkillcape()
        } else {
            purchaseConstructionSkillcape()
        }
    }

    private suspend fun Dialogue.explainConstructionSkillcape() {
        chatNpc(
            happy,
            "As you may know, skillcapes are only available to masters in a skill. I have spent my entire life building " +
                "houses and now I spend my time selling them! As a sign of my abilities I wear this Skillcape of Construction.",
        )
        chatNpc(
            happy,
            "If you ever have enough skill to build a demonic throne, come and talk to me and I'll sell you a skillcape like mine.",
        )
        chatNpc(
            happy,
            "The Cape of Construction also provides you with as many teleports as you like to any of the house portals or " +
                "even directly inside!",
        )
    }

    private suspend fun Dialogue.purchaseConstructionSkillcape() {
        chatPlayer(happy, "Can you sell me a Skillcape of Construction?")
        chatNpc(happy, "Certainly. That will be 99,000 coins please.")
        when (
            choice2(
                "Pay 99,000 coins",
                1,
                "No way, that's way too much!",
                2,
            )
        ) {
            1 -> completeSkillcapePurchase()
            2 -> chatPlayer(angry, "No way, that's way too much!")
        }
    }

    private suspend fun Dialogue.completeSkillcapePurchase() {
        if (access.inv.count("obj.coins") < 99_000) {
            chatNpc(sad, "You do not have enough money to purchase a cape for yourself.")
            return
        }
        if (access.inv.freeSpace() < 2) {
            chatNpc(
                neutral,
                "You'll need two free inventory slots before I can sell you a cape and hood.",
            )
            return
        }

        val coinDel = access.invDel(access.inv, "obj.coins", count = 99_000, strict = true)
        if (coinDel.failure) {
            chatNpc(sad, "You do not have enough money to purchase a cape for yourself.")
            return
        }

        chatPlayer(happy, "Here you go!")
        val capeAdd = access.invAdd(access.inv, "obj.skillcape_construction", 1)
        val hoodAdd = access.invAdd(access.inv, "obj.skillcape_construction_hood", 1)
        if (capeAdd.failure || hoodAdd.failure) {
            access.invAdd(access.inv, "obj.coins", 99_000)
            chatNpc(
                neutral,
                "You'll need two free inventory slots before I can sell you a cape and hood.",
            )
            return
        }

        chatNpc(happy, "Great! Here you go.")
    }

    /** Area names come straight out of `enum.poh_house_locations`, keyed by the same id the varbit holds. */
    private fun locationName(locationId: Int): String =
        HOUSE_LOCATION_NAMES[locationId] ?: "nowhere"

    private fun formatCoins(amount: Int): String =
        amount.toString().reversed().chunked(3).joinToString(",").reversed()

    private companion object {
        private const val HOUSE_COST = 1_000

        private val HOUSE_LOCATION_NAMES: Map<Int, String> by lazy {
            EnumHelper.of("enum.poh_house_locations".asRSCM(RSCMType.ENUM))
                .enum
                .values
                .entries
                .mapNotNull { (key, value) ->
                    val id = (key as? Number)?.toInt() ?: return@mapNotNull null
                    val name = value as? String ?: return@mapNotNull null
                    id to name
                }
                .toMap()
        }

        /** A new house is Basic wood in Rimmington; both vars are 1-based, 0 meaning "no house". */
        private const val STARTER_LOCATION = 1
        private const val STARTER_STYLE = 1
    }
}
