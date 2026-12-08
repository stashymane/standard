plugins {
    `version-catalog`

    alias(libs.plugins.mavenPublish)
    id("plugins.publish.github")
}

val standardModules = listOf(
    "coroutine-util",
    "cron",
    "data-core",
    "data-compose",
    "exposed-cursor-core",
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

catalog {
    versionCatalog {
        version("standard", project.version.toString())

        standardModules.forEach { module ->
            library(module, "dev.stashy.standard", module).versionRef("standard")
        }
    }
}
