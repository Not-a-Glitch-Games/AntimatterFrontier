// The version for every device: the data, art and sound in common/ and no Java.
// A mod may only add content under its own id, so the shared files get this flavor's.
val ownData = tasks.register<Sync>("ownData") {
    from(rootDir.resolve("common"))
    into(layout.buildDirectory.dir("own-data"))
    filteringCharset = "UTF-8"
    filesMatching("data/**/*.json") { filter { it.replace("antimatter_frontier", "antimatter_frontier_shared") } }
}
sourceSets.main { resources.setSrcDirs(listOf(layout.buildDirectory.dir("own-data").get().asFile)) }
// the SDK reads the folder itself, so it doesn't know which task fills it
tasks.matching { it.name in setOf("processResources", "verifyModSandbox", "buildMod", "test") }.configureEach { dependsOn(ownData) }

solarsim {
    modId.set("antimatter_frontier_shared")
    modName.set("Antimatter Frontier Shared")
    platforms.set(listOf("android", "desktop", "server", "ios", "tvos", "xbox", "vita", "wii"))
    description.set("Antimatter Frontier for every device, so all of them can play together: antimatter, a new species, a cruiser, two buildings and two game modes. Use this or the main version, not both.")
}
