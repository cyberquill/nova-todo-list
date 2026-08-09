@file:Suppress("UnstableApiUsage")

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Nova"

include(
    ":app",
    ":core:model",
    ":core:database",
    ":core:datastore",
    ":core:designsystem",
    ":core:ai",
    ":core:reminders",
    ":feature:tasks",
    ":feature:calendar",
    ":feature:settings",
)
