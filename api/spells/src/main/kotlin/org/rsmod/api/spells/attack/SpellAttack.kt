package org.rsmod.api.spells.attack

import org.rsmod.api.combat.commons.CombatAttack
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player

public interface SpellAttack {
    public suspend fun ProtectedAccess.attack(target: Npc, attack: CombatAttack.Spell)

    /** Calls [onCastAccepted] once after a successful cast check, before dispatching any hits. */
    public suspend fun ProtectedAccess.attack(
        target: Player,
        attack: CombatAttack.Spell,
        onCastAccepted: () -> Unit,
    )
}

public suspend fun SpellAttack.attack(
    access: ProtectedAccess,
    target: Player,
    attack: CombatAttack.Spell,
    onCastAccepted: () -> Unit,
): Unit = access.attack(target, attack, onCastAccepted)

public suspend fun SpellAttack.attack(
    access: ProtectedAccess,
    target: Npc,
    attack: CombatAttack.Spell,
): Unit = access.attack(target, attack)
