plugins {
    id("base-conventions")
}

kotlin {
    explicitApi()
}

val ALL_POSTGRES_BINARIES =
    listOf(
        "windows-amd64",
        "darwin-amd64",
        "darwin-arm64v8",
        "linux-amd64",
        "linux-amd64-alpine",
        "linux-arm64v8",
    )

fun hostPostgresBinary(): String {
    val os = System.getProperty("os.name").lowercase()
    val arch = System.getProperty("os.arch").lowercase()
    val arm = arch == "aarch64" || arch.startsWith("arm")
    return when {
        os.startsWith("windows") -> "windows-amd64"
        os.startsWith("mac") || os.startsWith("darwin") ->
            if (arm) "darwin-arm64v8" else "darwin-amd64"
        arm -> "linux-arm64v8"
        else -> "linux-amd64"
    }
}

val postgresBinaries: List<String> =
    when (val requested = providers.gradleProperty("postgresBinaries").orNull?.trim().orEmpty()) {
        "",
        "host" -> listOf(hostPostgresBinary())
        "all" -> ALL_POSTGRES_BINARIES
        else -> requested.split(',').map(String::trim).filter(String::isNotEmpty)
    }

val unknownPostgresBinaries = postgresBinaries - ALL_POSTGRES_BINARIES.toSet()

require(unknownPostgresBinaries.isEmpty()) {
    "Unknown -PpostgresBinaries values $unknownPostgresBinaries; " +
        "expected 'host', 'all', or a comma-separated subset of $ALL_POSTGRES_BINARIES"
}

dependencies {
    implementation(libs.embedded.postgres) { exclude(group = "io.zonky.test.postgres") }
    for (target in postgresBinaries) {
        runtimeOnly(
            "io.zonky.test.postgres:embedded-postgres-binaries-$target:" +
                libs.versions.postgres.binaries.get()
        )
    }
    implementation(libs.openrune.central.common)
    implementation(libs.jna)
    implementation(libs.kotlin.inline.logger)
    runtimeOnly(libs.logback.classic)
    implementation(libs.kotlin.coroutines.core)
    runtimeOnly(libs.postgresql)
    implementation(projects.api.serverConfig)
    implementation(projects.engine.game)
    implementation(projects.engine.module)
    implementation(projects.server.services)
}
