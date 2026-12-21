package org.rsmod.api.registry.zone

import net.rsprot.protocol.ServerProtCategory
import net.rsprot.protocol.game.outgoing.util.OpFlags
import net.rsprot.protocol.game.outgoing.zone.payload.LocAnim
import net.rsprot.protocol.game.outgoing.zone.payload.LocDel
import net.rsprot.protocol.game.outgoing.zone.payload.MapAnim
import net.rsprot.protocol.game.outgoing.zone.payload.MapProjAnimV5
import net.rsprot.protocol.game.outgoing.zone.payload.ObjAddV3
import net.rsprot.protocol.game.outgoing.specific.ObjAddSpecific
import net.rsprot.protocol.game.outgoing.zone.payload.ObjCountV2
import net.rsprot.protocol.game.outgoing.zone.payload.ObjDelV3
import net.rsprot.protocol.game.outgoing.zone.payload.SoundAreaV2
import net.rsprot.protocol.message.ZoneProt
import net.rsprot.protocol.internal.game.outgoing.info.CoordGrid as ProtocolCoordGrid
import org.rsmod.api.player.output.locAddChangePacket
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.obj.Obj
import org.rsmod.game.proj.ProjAnim
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneGrid

public object ZoneUpdateTransformer {
    public fun collectEnclosedProtList(updates: ZoneUpdateList): List<ZoneProt> = updates.protList

    public fun toPersistentLocChange(loc: LocInfo): ZoneProt =
        if (loc.id == LocRegistry.DELETED_LOC_ID) toLocDelProt(loc) else toLocAddChangeProt(loc)

    public fun toLocAddChangeProt(loc: LocInfo): ZoneProt =
        locAddChangePacket(loc.coords, loc.id, loc.shapeId, loc.angleId)

    public fun toLocDelProt(loc: LocInfo): ZoneProt {
        val zoneGrid = ZoneGrid.from(loc.coords)
        return LocDel(zoneGrid.x, zoneGrid.z, loc.shapeId, loc.angleId)
    }

    public fun toLocAnim(loc: LocInfo, seq: Int): ZoneProt {
        val zoneGrid = ZoneGrid.from(loc.coords)
        return LocAnim(seq, zoneGrid.x, zoneGrid.z, loc.shapeId, loc.angleId)
    }

    public fun toPersistentObjAdd(obj: Obj, observerId: Long?, cycle: Int): ZoneProt? =
        if (obj.isVisibleTo(observerId)) {
            obj.toObjAdd(cycle)
        } else {
            null
        }

    public fun toPersistentObjAddSpecific(
        obj: Obj,
        observerId: Long?,
        cycle: Int,
    ): ObjAddSpecific? =
        if (obj.isVisibleTo(observerId)) {
            obj.toObjAddSpecific(cycle)
        } else {
            null
        }

    public fun toPublicObjAddProt(obj: Obj): ZoneProt =
        obj.toObjAdd(obj.timerCycle)

    public fun toPrivateObjAddProt(obj: Obj): ZoneProt {
        val prot = obj.toObjAdd(obj.timerCycle)
        return ObjAddPrivate(obj.copy(), prot)
    }

    public fun toPublicObjDelProt(obj: Obj): ZoneProt {
        val zoneGrid = ZoneGrid.from(obj.coords)
        return ObjDelV3(obj.type, obj.count, zoneGrid.x, zoneGrid.z)
    }

    public fun toPrivateObjDelProt(obj: Obj): ZoneProt {
        val zoneGrid = ZoneGrid.from(obj.coords)
        val prot = ObjDelV3(obj.type, obj.count, zoneGrid.x, zoneGrid.z)
        return ObjDelPrivate(obj.copy(), prot)
    }

    public fun toObjCountProt(obj: Obj, oldCount: Int, newCount: Int): ZoneProt {
        val zoneGrid = ZoneGrid.from(obj.coords)
        val prot = ObjCountV2(obj.type, oldCount, newCount, zoneGrid.x, zoneGrid.z)
        return ObjCountPrivate(obj.copy(), prot)
    }

    public fun toObjRevealProt(obj: Obj, cycle: Int): ZoneProt {
        val prot = obj.toObjAdd(cycle)
        return ObjReveal(obj.copy(), prot)
    }

    private fun Obj.toObjAdd(cycle: Int): ObjAddV3 {
        val zoneGrid = ZoneGrid.from(coords)
        return ObjAddV3(
            id = type,
            quantity = count,
            xInZone = zoneGrid.x,
            zInZone = zoneGrid.z,
            opFlags = OpFlags.ALL_SHOWN,
            timeUntilPublic = timeUntilPublic(cycle),
            timeUntilDespawn = timeUntilDespawn(cycle),
            ownershipType = ownership(),
            neverBecomesPublic = neverBecomesPublic,
        )
    }

    private fun Obj.toObjAddSpecific(cycle: Int): ObjAddSpecific =
        ObjAddSpecific(
            id = type,
            quantity = count,
            coordGrid = ProtocolCoordGrid(level, x, z),
            opFlags = OpFlags.ALL_SHOWN,
            timeUntilPublic = timeUntilPublic(cycle),
            timeUntilDespawn = timeUntilDespawn(cycle),
            ownershipType = ownership(),
            neverBecomesPublic = neverBecomesPublic,
        )

    private fun Obj.ownership(): Int =
        when {
            nullableReceiverId == null -> OWNERSHIP_NONE
            isPrivate -> OWNERSHIP_SELF
            else -> OWNERSHIP_OTHER
        }

    public fun toSoundAreaProt(
        source: CoordGrid,
        synth: Int,
        delay: Int,
        loops: Int,
        radius: Int,
        size: Int,
    ): ZoneProt {
        val zoneGrid = ZoneGrid.from(source)
        return SoundAreaV2(synth, delay, loops, radius, size, zoneGrid.x, zoneGrid.z)
    }

    public fun toMapAnimProt(spotanim: Int, coord: CoordGrid, height: Int, delay: Int): ZoneProt {
        val zoneGrid = ZoneGrid.from(coord)
        return MapAnim(spotanim, delay, height, zoneGrid.x, zoneGrid.z)
    }

    public fun toMapProjAnimProt(projAnim: ProjAnim): ZoneProt {
        return MapProjAnimV5(
            id = projAnim.spotanim,
            startHeight = projAnim.startHeight,
            endHeight = projAnim.endHeight,
            startTime = projAnim.startTime,
            endTime = projAnim.endTime,
            angle = projAnim.angle,
            progress = projAnim.progress,
            sourceIndex = projAnim.sourceIndex,
            targetIndex = projAnim.targetIndex,
            xInZone = projAnim.zoneGridX,
            zInZone = projAnim.zoneGridZ,
            endX = projAnim.endCoord.x,
            endZ = projAnim.endCoord.z,
            endLevel = projAnim.endCoord.level,
        )
    }

    private fun Obj.copy(): Obj =
        Obj(coords, entity, creationCycle, receiverId, ownerId).also { it.copyTimers(this) }

    private const val OWNERSHIP_NONE = 0
    private const val OWNERSHIP_SELF = 1
    private const val OWNERSHIP_OTHER = 2

    public interface PartialFollowsZoneProt : ZoneProt {
        public val backing: ZoneProt

        override val protId: Int
            get() = backing.protId

        override val category: ServerProtCategory
            get() = backing.category
    }

    public interface ObjPrivateZoneProt : PartialFollowsZoneProt {
        public val obj: Obj

        public fun isVisibleTo(observer: Long?): Boolean = obj.isVisibleTo(observer)
    }

    public class ObjAddPrivate(override val obj: Obj, override val backing: ZoneProt) :
        ObjPrivateZoneProt

    public class ObjDelPrivate(override val obj: Obj, override val backing: ZoneProt) :
        ObjPrivateZoneProt

    public class ObjCountPrivate(override val obj: Obj, override val backing: ZoneProt) :
        ObjPrivateZoneProt

    public class ObjReveal(public val obj: Obj, override val backing: ZoneProt) :
        PartialFollowsZoneProt
}
