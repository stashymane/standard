plugins {
    `version-catalog`

    alias(libs.plugins.mavenPublish)
    id("plugins.publish.github")
}

val standardModules = listOf(
    "coroutine-util",
    "cron",
    "data",
    "data-compose",
    "exposed-cursor",
    "exposed-cursor-jdbc",
    "exposed-cursor-r2dbc",
    "exposed-model",
    "exposed-util",
    "model",
    "navigation",
    "ui-animation",
    "ui-components",
    "ui-gradients",
    "ui-responsive",
    "util-time",
    "worker-core",
    "worker-exposed-core",
    "worker-exposed-jdbc",
    "worker-exposed-r2dbc",
    "worker-ktor",
)

// Aliases cannot be a prefix of another alias, otherwise Gradle will not generate an accessor for them.
val aliasOverrides = mapOf(
    "data" to "data-core",
    "exposed-cursor" to "exposed-cursor-core",
)

catalog {
    versionCatalog {
        version("standard", project.version.toString())

        standardModules.forEach { module ->
            library(aliasOverrides[module] ?: module, "dev.stashy.standard", module).versionRef("standard")
        }
    }
}
