package org.rsmod.game.inv

/**
 * Live inventory arrays are reserved for transaction commit. Content and tests must not write
 * slots through this access.
 */
@RequiresOptIn(
    message = "Inventory backing arrays and restoreSlot are only for transaction commit and login restore.",
    level = RequiresOptIn.Level.ERROR,
)
public annotation class InventoryBackingAccess
