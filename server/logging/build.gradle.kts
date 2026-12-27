plugins {
    id("base-conventions")
}

dependencies {
    // `api`: LogMarkers exposes org.slf4j.Marker, and the console converters extend logback types.
    api(libs.logback.classic)
}
