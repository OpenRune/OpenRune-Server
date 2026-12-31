package org.rsmod.api.mcp.tools

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.mcp.GameThread
import org.rsmod.api.mcp.McpArgs
import org.rsmod.api.mcp.McpField
import org.rsmod.api.mcp.McpTool
import org.rsmod.api.player.events.interact.LocCategoryEvents
import org.rsmod.api.player.events.interact.LocContentEvents
import org.rsmod.api.player.events.interact.LocEvents
import org.rsmod.api.player.events.interact.LocUnimplementedEvents
import org.rsmod.api.player.events.interact.NpcContentEvents
import org.rsmod.api.player.events.interact.NpcEvents
import org.rsmod.api.player.events.interact.NpcUnimplementedEvents
import org.rsmod.events.EventBus
import org.rsmod.events.SuspendEvent
import org.rsmod.tools.mcp.content.ContentLookup.Companion.handlerLookup as sourceHandlers

internal class HandlerLookupTool
@Inject
constructor(private val gameThread: GameThread, private val eventBus: EventBus) :
    McpTool(
        name = "handler_lookup",
        description = "Live EventBus ops and content source hits for npc.* or loc.*.",
        fields = listOf(McpField.string("symbol", "npc.bob or loc.winch.", required = true)),
    ) {
    override fun call(args: McpArgs): Any {
        val symbol = args.string("symbol")
        val live =
            gameThread.call {
                when {
                    symbol.startsWith("npc.") -> npcHandlers(symbol)
                    symbol.startsWith("loc.") -> locHandlers(symbol)
                    else -> error("symbol must start with npc. or loc.")
                }
            }
        return "$live\n${sourceHandlers(symbol, 12)}"
    }

    private fun npcHandlers(symbol: String): String {
        val type = ServerCacheManager.getNpc(symbol) ?: error("No npc type for '$symbol'.")
        return buildString {
            append("$symbol ${type.id} ${type.name}")
            for (op in 1..5) {
                val index = op - 1
                val verb = type.actions.getOpOrNull(index).orEmpty()
                if (verb.isBlank() && !answers(NPC_OPS[index], type.id)) {
                    continue
                }
                append(" | op$op $verb")
                if (answers(NPC_OPS[index], type.id)) append(" type")
                if (answers(NPC_APPROACH[index], type.id)) append(" ap")
                if (type.contentGroup != -1 && answers(NPC_CONTENT[index], type.contentGroup)) {
                    append(" content")
                }
            }
        }
    }

    private fun locHandlers(symbol: String): String {
        val type = ServerCacheManager.getObject(symbol) ?: error("No loc type for '$symbol'.")
        return buildString {
            append("$symbol ${type.id} ${type.name}")
            for (op in 1..5) {
                val index = op - 1
                val verb = type.actions.getOpOrNull(index).orEmpty()
                if (verb.isBlank() && !answers(LOC_OPS[index], type.id)) {
                    continue
                }
                append(" | op$op $verb")
                if (answers(LOC_OPS[index], type.id)) append(" type")
                if (answers(LOC_APPROACH[index], type.id)) append(" ap")
                if (type.contentGroup != -1 && answers(LOC_CONTENT[index], type.contentGroup)) {
                    append(" content")
                }
                if (type.category != -1 && answers(LOC_CATEGORY[index], type.category)) {
                    append(" cat")
                }
            }
        }
    }

    private fun answers(event: Class<out SuspendEvent<*>>, key: Int): Boolean =
        eventBus.contains(event, key)

    private companion object {
        val NPC_OPS =
            listOf(
                NpcEvents.Op1::class.java,
                NpcEvents.Op2::class.java,
                NpcEvents.Op3::class.java,
                NpcEvents.Op4::class.java,
                NpcEvents.Op5::class.java,
            )
        val NPC_APPROACH =
            listOf(
                NpcEvents.Ap1::class.java,
                NpcEvents.Ap2::class.java,
                NpcEvents.Ap3::class.java,
                NpcEvents.Ap4::class.java,
                NpcEvents.Ap5::class.java,
            )
        val NPC_CONTENT =
            listOf(
                NpcContentEvents.Op1::class.java,
                NpcContentEvents.Op2::class.java,
                NpcContentEvents.Op3::class.java,
                NpcContentEvents.Op4::class.java,
                NpcContentEvents.Op5::class.java,
            )
        val NPC_FALLBACK =
            listOf(
                NpcUnimplementedEvents.Op1::class.java,
                NpcUnimplementedEvents.Op2::class.java,
                NpcUnimplementedEvents.Op3::class.java,
                NpcUnimplementedEvents.Op4::class.java,
                NpcUnimplementedEvents.Op5::class.java,
            )
        val LOC_OPS =
            listOf(
                LocEvents.Op1::class.java,
                LocEvents.Op2::class.java,
                LocEvents.Op3::class.java,
                LocEvents.Op4::class.java,
                LocEvents.Op5::class.java,
            )
        val LOC_APPROACH =
            listOf(
                LocEvents.Ap1::class.java,
                LocEvents.Ap2::class.java,
                LocEvents.Ap3::class.java,
                LocEvents.Ap4::class.java,
                LocEvents.Ap5::class.java,
            )
        val LOC_CONTENT =
            listOf(
                LocContentEvents.Op1::class.java,
                LocContentEvents.Op2::class.java,
                LocContentEvents.Op3::class.java,
                LocContentEvents.Op4::class.java,
                LocContentEvents.Op5::class.java,
            )
        val LOC_CATEGORY =
            listOf(
                LocCategoryEvents.Op1::class.java,
                LocCategoryEvents.Op2::class.java,
                LocCategoryEvents.Op3::class.java,
                LocCategoryEvents.Op4::class.java,
                LocCategoryEvents.Op5::class.java,
            )
        val LOC_FALLBACK =
            listOf(
                LocUnimplementedEvents.Op1::class.java,
                LocUnimplementedEvents.Op2::class.java,
                LocUnimplementedEvents.Op3::class.java,
                LocUnimplementedEvents.Op4::class.java,
                LocUnimplementedEvents.Op5::class.java,
            )
    }
}
