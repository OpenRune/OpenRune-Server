package dev.openrune.codec.osrs.impl

import dev.openrune.definition.opcode.DefinitionOpcode
import dev.openrune.definition.opcode.OpcodeDefinitionCodec
import dev.openrune.definition.opcode.OpcodeList
import dev.openrune.definition.opcode.OpcodeType
import dev.openrune.definition.opcode.OpcodeType.BOOLEAN.enumType
import dev.openrune.definition.type.InventoryType
import dev.openrune.types.InvScope
import dev.openrune.types.InvStackType
import dev.openrune.types.InvStock
import dev.openrune.types.InventoryServerType

class InventoryServerCodec(
    val types: Map<Int, InventoryType>? = null,
    val custom: Map<Int, InventoryServerType>? = emptyMap(),
) : OpcodeDefinitionCodec<InventoryServerType>() {

    override val definitionCodec =
        OpcodeList<InventoryServerType>().apply {
            add(DefinitionOpcode(1, OpcodeType.USHORT, InventoryServerType::size))
            add(DefinitionOpcode(2, OpcodeType.USHORT, InventoryServerType::flags))
            add(DefinitionOpcode(3, enumType<InvStackType>(), InventoryServerType::stack))
            add(DefinitionOpcode(4, enumType<InvScope>(), InventoryServerType::scope))
            add(
                DefinitionOpcode(
                    5,
                    decode = { buf, def, _ ->
                        def.stock =
                            List(buf.readByte().toInt()) {
                                InvStock(
                                    buf.readInt(),
                                    buf.readUnsignedShort(),
                                    buf.readUnsignedShort(),
                                )
                            }
                    },
                    encode = { buf, def ->
                        buf.writeByte(def.stock.size)
                        def.stock.forEach {
                            buf.writeInt(it.obj)
                            buf.writeShort(it.count)
                            buf.writeShort(it.restockCycles)
                        }
                    },
                )
            )
            add(DefinitionOpcode(6, OpcodeType.USHORT, InventoryServerType::overstockThreshold))
            add(DefinitionOpcode(7, OpcodeType.USHORT, InventoryServerType::overstockPercent))
            add(DefinitionOpcode(8, OpcodeType.STRING, InventoryServerType::name))
            add(DefinitionOpcode(9, OpcodeType.USHORT, InventoryServerType::sellMultiplier))
            add(DefinitionOpcode(10, OpcodeType.USHORT, InventoryServerType::buyMultiplier))
            add(DefinitionOpcode(11, OpcodeType.USHORT, InventoryServerType::delta))
        }

    override fun InventoryServerType.createData() {
        if (types == null) return
        val inventoryType = types[id] ?: return
        size = inventoryType.size
        val customData = custom?.get(id)

        if (customData != null) {
            scope = customData.scope
            stack = customData.stack
            flags = customData.flags
            stock = customData.stock
            overstockThreshold = customData.overstockThreshold
            overstockPercent = customData.overstockPercent
            name = customData.name
            sellMultiplier = customData.sellMultiplier
            buyMultiplier = customData.buyMultiplier
            delta = customData.delta
        }
    }

    override fun createDefinition(): InventoryServerType = InventoryServerType()
}
