pluginManagement {
    repositories { mavenLocal(); maven("https://solarsim.fun/cdn/maven/"); google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositories { mavenLocal(); maven("https://solarsim.fun/cdn/maven/"); google(); mavenCentral() }
}
rootProject.name = "antimatter-frontier"
include("full", "shared")
