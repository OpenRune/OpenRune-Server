package dtx.rs

import dtx.core.ArgKey
import dtx.core.ArgMap

public object RollContribution {
    public val SHARE: ArgKey<Double> = ArgKey("rollContributionShare", 1.0)

    public fun shareOf(args: ArgMap): Double = args[SHARE].coerceIn(0.0, 1.0)
}
