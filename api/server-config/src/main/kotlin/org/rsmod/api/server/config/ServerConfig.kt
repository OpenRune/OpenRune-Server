package org.rsmod.api.server.config

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty

@JsonIgnoreProperties(ignoreUnknown = true)
public data class OpenRuneCentralGameConfig(
    @JsonProperty("same-instance") val sameInstance: Boolean = false,
    @JsonProperty("http-port") val httpPort: Int = 8080,
    val host: String = "",
    @JsonProperty("link-port") val linkPort: Int = 9091,
    @JsonProperty("world-key") val worldKey: String = "",
    val postgres: CentralPostgresYaml? = null,
) {
    // `ServerConfig` is logged at startup; never print the world-link secret.
    override fun toString(): String =
        "OpenRuneCentralGameConfig(sameInstance=$sameInstance, httpPort=$httpPort, " +
            "host=$host, linkPort=$linkPort, worldKey=${redactSecret(worldKey)}, " +
            "postgres=$postgres)"
}

public data class CentralPostgresYaml(
    @JsonProperty("jdbc-url") val jdbcUrl: String = "",
    val user: String = "openrune",
    val password: String = "openrune",
    @JsonProperty("pool-size") val poolSize: Int = 10,
    @JsonProperty("embedded-pgdata-dir") val embeddedPgdataDir: String = ".data/postgres",
) {
    override fun toString(): String =
        "CentralPostgresYaml(jdbcUrl=${redactJdbcUrl(jdbcUrl)}, user=$user, password=${redactSecret(password)}, " +
            "poolSize=$poolSize, embeddedPgdataDir=$embeddedPgdataDir)"
}

@JsonIgnoreProperties(ignoreUnknown = true)
public data class GameDatabaseYaml(
    val postgres: PostgresDbYaml? = null,
)

public data class PostgresDbYaml(
    @JsonProperty("jdbc-url") val jdbcUrl: String = "",
    val user: String = "openrune",
    val password: String = "openrune",
) {
    override fun toString(): String =
        "PostgresDbYaml(jdbcUrl=${redactJdbcUrl(jdbcUrl)}, user=$user, password=${redactSecret(password)})"
}

@JsonIgnoreProperties(ignoreUnknown = true)
public data class GameplayConfig(
    @JsonProperty("quest-requirements")
    val questRequirements: QuestRequirementsYaml = QuestRequirementsYaml(),
    @JsonProperty("drop-rates")
    val dropRates: DropRatesYaml = DropRatesYaml(),
    @JsonProperty("clue-scrolls")
    val clueScrolls: ClueScrollsYaml = ClueScrollsYaml(),
    @JsonProperty("level-up-popups")
    val levelUpPopups: Boolean = false,
    @JsonProperty("level-up-popup-interval")
    val levelUpPopupInterval: Int = 30,
    @JsonProperty("idle-logout")
    val idleLogout: Boolean = true,
    @JsonProperty("home-teleport-cooldown")
    val homeTeleportCooldown: Int = 30,
    @JsonProperty("random-events")
    val randomEvents: Boolean = true,
    val gravestones: GravestonesYaml = GravestonesYaml(),
    @JsonProperty("bots-enabled")
    val botsEnabled: Boolean = true,
    @JsonProperty("run-energy") val runEnergy: RunEnergyYaml = RunEnergyYaml(),
    @JsonProperty("farming-growth-rate") val farmingGrowthRate: Int = 1,
    @JsonProperty("auto-pickpocket")
    val autoPickpocket: Boolean = false,
    @JsonProperty("auto-stall-theft")
    val autoStallTheft: Boolean = false,
    @JsonProperty("tutorial-island-start")
    val tutorialIslandStart: Boolean = false,
)

@JsonIgnoreProperties(ignoreUnknown = true)
public data class GravestonesYaml(
    val enabled: Boolean = true,
)

@JsonIgnoreProperties(ignoreUnknown = true)
public data class ClueScrollsYaml(
    @JsonProperty("base-capacity")
    val baseCapacity: Int = 2,
)

@JsonIgnoreProperties(ignoreUnknown = true)
public data class DropRatesYaml(
    val multiplier: Double = 1.0,
)

@JsonIgnoreProperties(ignoreUnknown = true)
public data class RunEnergyYaml(
    @JsonProperty("drain-denominator") val drainDenominator: Int = 1,
    val infinite: Boolean = false,
)

@JsonIgnoreProperties(ignoreUnknown = true)
public data class QuestRequirementsYaml(
    val mode: String = "assume-completed",
    @JsonProperty("virtual-completions")
    val virtualCompletions: Set<String> = emptySet(),
    @JsonProperty("virtual-lines")
    val virtualLines: Set<String> = emptySet(),
)

@JsonIgnoreProperties(ignoreUnknown = true)
public data class ServerConfig(
    val name: String,
    @JsonProperty("game-port") val gamePort: Int,
    val revision: Int,
    val environment: String,
    val world: Int,
    /** Every mode this world serves, first one being its default. Empty means `main` only. */
    @JsonProperty("world-types") val worldTypes: List<String> = emptyList(),
    val gameplay: GameplayConfig = GameplayConfig(),
    val database: GameDatabaseYaml? = null,
    val central: OpenRuneCentralGameConfig? = null,
    @JsonProperty("login-timing-logs") val loginTimingLogs: Boolean = false,
    @JsonProperty("social-pm-trace-logs") val socialPmTraceLogs: Boolean = false,
    @JsonProperty("websocket") val webSocket: WebSocketBridgeConfig = WebSocketBridgeConfig(),
    val mcp: McpConfig = McpConfig(),
)

/**
 * MCP server and dashboard for developers. It controls the live world without asking for a login,
 * so it is off by default and only ever answers on this machine.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class McpConfig(
    val enabled: Boolean = false,
    val port: Int = 7770,
    /** Where a client on this machine runs OpenRune-DeveloperTools, for the dashboard. */
    @JsonProperty("client-port") val clientPort: Int = 7780,
    /** Download every RSProx recording bin on MCP start. Off by default; the API is used instead. */
    @JsonProperty("download-recordings") val downloadRecordings: Boolean = false,
)

/**
 * Bridge that lets a browser webclient (which only speaks WebSocket) reach this server's
 * plain-TCP [ServerConfig.gamePort]. See `WebSocketBridgeService` in `api:net` for what actually
 * listens on [port] — this is just its config. [tls] is unset (no TLS) by default, matching local
 * dev served over plain `http://`, where browsers don't require `wss://`.
 *
 * Opt-in: a server that never serves a browser client should not be opening a second listener, so
 * [enabled] is off unless `websocket.enabled: true` is set in game.yml.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class WebSocketBridgeConfig(
    val enabled: Boolean = false,
    val port: Int = 8091,
    val host: String = "0.0.0.0",
    @JsonProperty("proxy-protocol") val proxyProtocol: Boolean = true,
    @JsonProperty("trusted-proxies") val trustedProxies: List<String> = emptyList(),
    @JsonProperty("allowed-origins") val allowedOrigins: List<String> = emptyList(),
    @JsonProperty("max-connections") val maxConnections: Int = 0,
    @JsonProperty("max-connections-per-address") val maxConnectionsPerAddress: Int = 20,
    @JsonProperty("direct-pipeline") val directPipeline: Boolean = false,
    val tls: WebSocketTlsConfig? = null,
)

/**
 * Enables `wss://` on the bridge — required the moment a *production* ClientLabs host points at
 * this server (browsers block an `https://` page from opening a plain `ws://` connection —
 * "mixed content"). Local dev, served over plain `http://`, never needs this.
 *
 * Two ways to get a certificate — pick one:
 *  - Leave [certPath]/[keyPath] unset and set [domain] + [email]: a certificate is obtained and
 *    renewed automatically from the ACME CA at [caDirectoryUrl] (Let's Encrypt by default) via
 *    the HTTP-01 challenge, which briefly needs [challengePort] reachable from the public internet
 *    during each check — nothing else has to run there, and it's only bound for the check itself.
 *  - Or set [certPath]/[keyPath] to your own PEM certificate chain + unencrypted PKCS#8 private
 *    key, if you already have a certificate or can't expose a challenge port.
 *
 * See `WebSocketTlsManager`/`AcmeCertificateProvisioner` in `api:net` for what actually does this.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public data class WebSocketTlsConfig(
    val enabled: Boolean = false,
    val domain: String? = null,
    val email: String? = null,
    @JsonProperty("cert-path") val certPath: String? = null,
    @JsonProperty("key-path") val keyPath: String? = null,
    @JsonProperty("cert-dir") val certDir: String = ".data/tls",
    @JsonProperty("ca-directory-url") val caDirectoryUrl: String = "acme://letsencrypt.org",
    @JsonProperty("challenge-port") val challengePort: Int = 80,
)

/** Masks a secret for `toString()`; an empty value stays visible so "unset" is still obvious. */
private fun redactSecret(value: String): String = if (value.isEmpty()) "" else "***"

private val JDBC_PASSWORD_PARAM = Regex("(?i)(password=)[^&;]*")

/** JDBC URLs may carry credentials as a query parameter (`...?user=x&password=y`). */
private fun redactJdbcUrl(url: String): String = url.replace(JDBC_PASSWORD_PARAM, "$1***")
