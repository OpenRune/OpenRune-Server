package org.rsmod.api.death

/**
 * A cleanup that only loses what a death-retrieval chest still holds. A minigame that runs its own
 * death in place of the standard sequence runs these on a death it treats as unsafe.
 */
public interface PlayerDeathRetrievalHook : PlayerDeathCleanupHook
