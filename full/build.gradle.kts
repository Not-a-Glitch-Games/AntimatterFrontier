// The main version: everything in common/, and Java that runs the reactors. Android, desktop and dedicated servers.
sourceSets.main { resources.srcDir(rootDir.resolve("common")) }

solarsim {
    modId.set("antimatter_frontier")
    modName.set("Antimatter Frontier")
    platforms.set(listOf("android", "desktop", "server"))
    entrypoint.set("com.notaglitch.antimatterfrontier.AntimatterFrontier")
    allowedPackages.set(listOf("com.notaglitch.antimatterfrontier"))
    description.set("Run antimatter reactors that can breach, fly faster with antimatter drives, and arm your fleet. With a new species, a cruiser, two buildings, two game modes and a lab. For Android, desktop and servers.")
}
