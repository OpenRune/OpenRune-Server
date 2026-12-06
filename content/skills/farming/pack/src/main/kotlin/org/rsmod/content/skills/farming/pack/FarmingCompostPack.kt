package org.rsmod.content.skills.farming.pack

import dev.openrune.definition.dbtables.DBRowBuilder
import dev.openrune.rscm.RSCM.asRSCM

object FarmingCompostTable {
    fun write(row: DBRowBuilder, kind: String): Unit = with(row) {
        if (kind == "NONE") {
            column(FarmingTables.COMPOST_CAPACITY, 10_000)
            column(FarmingTables.COMPOST_CHARGES_PER_BUCKET, 2)
            return@with
        }
        val (bucket, noted) = when (kind) {
            "NORMAL" -> "obj.bucket_compost" to "obj.cert_bucket_compost"
            "SUPER" -> "obj.bucket_supercompost" to "obj.cert_bucket_supercompost"
            "ULTRA" -> "obj.bucket_ultracompost" to "obj.cert_bucket_ultracompost"
            else -> error("Unknown compost kind: $kind")
        }
        column(
            FarmingTables.COMPOST_BUCKETS,
            bucket.asRSCM(), kind, "obj.bucket_empty".asRSCM(),
            noted.asRSCM(), kind, "obj.cert_bucket_empty".asRSCM(),
        )
        val upgrades = mutableListOf<Any>()
        if (kind == "NORMAL") {
            for ((index, potion) in SUPERCOMPOST_POTIONS.withIndex()) {
                val remainder = SUPERCOMPOST_POTIONS.getOrElse(index - 1) { "obj.vial_empty" }
                upgrades.addAll(listOf(
                    "obj.bucket_compost".asRSCM(), potion.asRSCM(), 1,
                    "obj.bucket_supercompost".asRSCM(), remainder.asRSCM(), 0, 0, 0, "POTION",
                ))
            }
            upgrades.addAll(listOf(
                "obj.bucket_compost".asRSCM(), "obj.hosidius_saltpetre".asRSCM(), 3,
                "obj.bucket_supercompost".asRSCM(), "obj.hosidius_saltpetre".asRSCM(), 20, 1, 4, "SALTPETRE",
            ))
        }
        if (kind == "SUPER") {
            upgrades.addAll(listOf(
                "obj.bucket_supercompost".asRSCM(), "obj.fossil_volcanic_ash".asRSCM(), 2,
                "obj.bucket_ultracompost".asRSCM(), "obj.fossil_volcanic_ash".asRSCM(), 11, 2, 2, "ASH",
            ))
        }
        if (upgrades.isNotEmpty()) column(FarmingTables.COMPOST_UPGRADES, *upgrades.toTypedArray())
    }

    private val SUPERCOMPOST_POTIONS =
        listOf(
            "obj.supercompost_potion_1",
            "obj.supercompost_potion_2",
            "obj.supercompost_potion_3",
            "obj.supercompost_potion_4",
        )
}
