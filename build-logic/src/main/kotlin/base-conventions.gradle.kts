plugins {
    id("formatter-conventions")
    id("kotlin-conventions")
    id("publish-conventions")
    id("test-conventions")
}

val catalogs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    implementation(catalogs.findLibrary("guice").get())
}

if (path != ":or-cache" && path != ":engine:map" && path != ":engine:routefinder") {
    dependencies {
        implementation(project(":or-cache"))
    }
}

// Every content script builds on the plugin-commons aggregate; `-pack` siblings only carry cache
// data, so they stay off the api/engine classpath.
if (path.startsWith(":content:") && !name.endsWith("-pack")) {
    dependencies {
        implementation(project(":api:plugin-commons"))
    }
}
