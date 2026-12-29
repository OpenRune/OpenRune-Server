package org.rsmod.api.utils.format

import java.text.NumberFormat
import java.util.Locale

public val Number.formatAmount: String
    get() = NumberFormat.getInstance(Locale.US).format(this)
