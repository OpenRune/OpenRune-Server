package org.rsmod.api.player.skilling

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.invtx.InvCost
import org.rsmod.api.invtx.InvGain
import org.rsmod.api.invtx.invAdd
import org.rsmod.api.invtx.invConsume
import org.rsmod.api.invtx.invConsumeAndAdd
import org.rsmod.api.player.events.skilling.SkillingActionCompleteEvent
import org.rsmod.api.player.events.skilling.SkillingActionContext
import org.rsmod.api.player.events.skilling.SkillingInput
import org.rsmod.api.player.events.skilling.SkillingProduct
import org.rsmod.api.player.events.skilling.SkillingProductPrepareEvent
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.stat.statAdvance
import org.rsmod.events.EventBus
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.objtx.TransactionResultList

/**
 * - [Success]: the product was added or destroyed and its inputs, if any, were consumed.
 * - [InventoryFull]: no room for the product. Nothing was consumed.
 * - [Cancelled]: a subscriber cancelled the product, or its inputs were no longer in the
 *   inventory or virtual storage. Nothing was consumed.
 */
public enum class SkillingAwardResult {
    Success,
    InventoryFull,
    Cancelled,
}

public fun ProtectedAccess.awardSkillingProduct(product: SkillingProduct): SkillingAwardResult {
    if (!product.isBonus) {
        publish(SkillingProductPrepareEvent(product))
    }
    return awardPreparedSkillingProduct(product)
}

/**
 * Finishes an already published prepare event. A destroyed primary product still pays inputs,
 * awards byproducts and completes with count zero. [onCommit] runs before XP and completion hooks.
 */
public fun ProtectedAccess.awardPreparedSkillingProduct(
    product: SkillingProduct,
    destroyProduct: Boolean = false,
    onCommit: () -> Unit = {},
): SkillingAwardResult {
    if (product.cancelled) {
        return SkillingAwardResult.Cancelled
    }

    if (!destroyProduct || product.inputs.isNotEmpty() || product.byproducts.isNotEmpty()) {
        val transaction = player.addProduct(product, destroyProduct)
        if (!transaction.success) {
            return transaction.failureResult(product)
        }
    }

    if (destroyProduct) product.count = 0
    onCommit()
    if (product.grantsExperience && product.experience > 0.0) {
        statAdvance(product.skill, product.experience)
    }

    player.recordSkillingProduct(product.skill, product.item, product.count)
    publish(product.toCompleteEvent())
    return SkillingAwardResult.Success
}

public fun Player.awardSkillingProduct(
    eventBus: EventBus,
    product: SkillingProduct,
): SkillingAwardResult {
    if (!product.isBonus) {
        eventBus.publish(SkillingProductPrepareEvent(product))
    }
    if (product.cancelled) {
        return SkillingAwardResult.Cancelled
    }

    val transaction = addProduct(product)
    if (!transaction.success) {
        return transaction.failureResult(product)
    }

    if (product.grantsExperience && product.experience > 0.0) {
        statAdvance(product.skill, product.experience)
    }

    recordSkillingProduct(product.skill, product.item, product.count)
    eventBus.publish(product.toCompleteEvent())
    return SkillingAwardResult.Success
}

/** For an action that failed outright: takes [inputs], all or nothing, and publishes no event. */
public fun ProtectedAccess.consumeSkillingInputs(inputs: List<SkillingInput>): Boolean =
    player.invConsume(player.inv, inputs.toCosts()).success

private fun Player.addProduct(
    product: SkillingProduct,
    destroyProduct: Boolean = false,
): TransactionResultList<InvObj> {
    val destination = product.destination
    if (destroyProduct && product.byproducts.isEmpty()) {
        return invConsume(inv, product.inputs.toCosts())
    }
    if (product.inputs.isEmpty() && product.byproducts.isEmpty() && destination == null) {
        return invAdd(inv, product.item, product.count, vars = product.vars)
    }
    val primary = if (destroyProduct) product.byproducts.first() else null
    val rest = if (destroyProduct) product.byproducts.drop(1) else product.byproducts
    return invConsumeAndAdd(
        inv,
        product.inputs.toCosts(),
        (primary?.item ?: product.item).asRSCM(RSCMType.OBJ),
        primary?.count ?: product.count,
        rest.map { InvGain(it.item.asRSCM(RSCMType.OBJ), it.count) },
        into = destination ?: inv,
        vars = if (destroyProduct) 0 else product.vars,
    )
}

private fun List<SkillingInput>.toCosts(): List<InvCost> =
    map { InvCost(it.item.asRSCM(RSCMType.OBJ), it.count, it.item) }

private fun TransactionResultList<InvObj>.failureResult(product: SkillingProduct) =
    if (product.inputs.isNotEmpty() && err.isMissingInput()) {
        SkillingAwardResult.Cancelled
    } else {
        SkillingAwardResult.InventoryFull
    }

private fun org.rsmod.objtx.TransactionResult.Err?.isMissingInput(): Boolean =
    this == org.rsmod.objtx.TransactionResult.ObjNotFound ||
        this == org.rsmod.objtx.TransactionResult.NotEnoughObjCount

private fun SkillingProduct.toCompleteEvent(): SkillingActionCompleteEvent =
    SkillingActionCompleteEvent(
        player = player,
        context =
            SkillingActionContext.Product(
                skill = skill,
                item = item,
                count = count,
                experienceGranted = if (grantsExperience) experience else 0.0,
                source = source,
                isBonus = isBonus,
                inputCount = inputs.sumOf { it.count },
            ),
    )
