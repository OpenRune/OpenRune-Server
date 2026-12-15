package org.rsmod.content.bosses.yama

import org.rsmod.api.bosses.dsl.*
import org.rsmod.api.bosses.spec.Effect
import org.rsmod.content.bosses.yama.YamaElements.FIRE
import org.rsmod.content.bosses.yama.YamaElements.SHADOW

/** What Yama does on the way into and out of a Judge of Yama intermission. */
internal object YamaIntermission {
    private val JUDGE_AREAS =
        listOf(area(spawnTile(-26, 0), spawnTile(-18, 24)), area(spawnTile(24, 0), spawnTile(32, 24)))

    val flaresDie: Effect =
        asNpc(ownedNpcs("npc.yama_voidflare"), sequence(anim("seq.npc_voidflare_death"), after(FLARE_GONE, despawnSelf())))

    /** Yama opens a portal under everyone; they fall through six ticks later, glyphs gone before that. */
    fun portalCut(returnAbility: String): Effect =
        sequence(
            invulnerable(),
            say("Enough."),
            anim("seq.npc_yama01_portal01"),
            spotanim("spotanim.vfx_yama_portal_shadow_spotanim01"),
            onEach(playersIn(YamaHazards.ARENA), spotanimOn(CurrentTarget, FLOOR_PORTAL, slot = PORTAL_SLOT)),
            flaresDie,
            after(GLYPHS_OUT, sequence(clearGlyphs(), onEach(playersIn(YamaHazards.ARENA), external(YamaJudge.FALL)))),
            after(FADE_AT, onEach(playersIn(YamaHazards.ARENA), external(YamaJudge.FADE_OUT))),
            after(SEND_AT, onEach(playersIn(YamaHazards.ARENA), external(YamaJudge.SEND, returnAbility))),
        )

    /** Runs when the Judge dies: everyone goes back to the arena and Yama is fightable again. */
    fun returning(next: String, setup: Effect): Effect =
        sequence(
            *JUDGE_AREAS.map { judgeArea ->
                    sequence(
                        onEach(playersIn(judgeArea), spotanimOn(CurrentTarget, FLOOR_PORTAL, delay = DEATH_PORTAL_DELAY)),
                        after(LEAVE_AT, onEach(playersIn(judgeArea), external(YamaJudge.LEAVE))),
                    )
                }
                .toTypedArray(),
            after(
                RESUME_AT,
                sequence(vulnerable(), setVarn(YamaVarns.RESIST, 0), setup, transitionTo(next)),
            ),
        )

    private fun clearGlyphs(): Effect =
        sequence(
            *YamaArena.GLYPHS.map { glyph ->
                    val loc = spawnTile(glyph.dx, glyph.dz)
                    sequence(
                        *listOf(FIRE, SHADOW).map { element ->
                                whenever(
                                    varnIs(glyph.varn, element.value),
                                    sequence(
                                        replaceLoc(loc, element.glyphDeactivate),
                                        after(1, replaceLoc(loc, GLYPH_INACTIVE)),
                                    ),
                                )
                            }
                            .toTypedArray(),
                        setVarn(glyph.varn, 0),
                    )
                }
                .toTypedArray()
        )

    private const val FLOOR_PORTAL = "spotanim.vfx_yama_floor_portal_spotanim01"
    private const val GLYPH_INACTIVE = "loc.floorkit_summoning03_inactive"
    private const val PORTAL_SLOT = 5
    private const val FLARE_GONE = 3
    private const val GLYPHS_OUT = 2
    private const val FADE_AT = 4
    private const val SEND_AT = 6
    private const val DEATH_PORTAL_DELAY = 90
    private const val LEAVE_AT = 5
    private const val RESUME_AT = 7
}
