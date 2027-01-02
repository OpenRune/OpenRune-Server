package org.rsmod.api.analytics

import org.rsmod.plugin.module.PluginModule

public class AnalyticsModule : PluginModule() {
    override fun bind() {
        bindInstance<TrackingAgent>()
    }
}
