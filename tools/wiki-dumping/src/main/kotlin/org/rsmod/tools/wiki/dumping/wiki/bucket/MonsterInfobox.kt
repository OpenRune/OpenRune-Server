package org.rsmod.tools.wiki.dumping.wiki.bucket

/** One version of a wiki monster page: the npc ids it covers and its filled-in [fields]. */
data class MonsterInfobox(
    val ids: List<Int>,
    val isDefault: Boolean,
    val fields: Map<String, String>,
)

private const val BUCKET = "infobox_monster"

suspend fun BucketSource.monsterInfoboxes(
    fields: Collection<String>,
    cacheKey: String,
): List<MonsterInfobox> =
    rows(BUCKET, listOf("id", "default_version") + fields, cacheKey = cacheKey).map { row ->
        MonsterInfobox(
            ids = row.get("id")?.mapNotNull { it.asText().toIntOrNull() }.orEmpty(),
            // The api leaves a boolean out when it is false and sends an empty string when true.
            isDefault = row.has("default_version"),
            fields =
                fields
                    .mapNotNull { field -> row.get(field)?.let { field to it.asText() } }
                    .toMap(),
        )
    }
