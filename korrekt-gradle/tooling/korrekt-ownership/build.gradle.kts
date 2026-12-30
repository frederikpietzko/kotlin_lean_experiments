// Who owns each mutable object: the check that makes it right to translate objects to values.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

dependencies {
    api(project(":korrekt-frontend"))
}
