plugins {
    id("net.notaglitch.solarsim.mod") version "0.1.0-0.8.8c8.6"
}
group = "net.notaglitch.solarsim.antimatterfrontier"
version = "0.1.0"
solarsim {
    modId.set("antimatter_frontier")
    modName.set("Antimatter Frontier")
    modVersion.set("0.1.0")
    minGameVersion.set("0.8.8c8.6")
    side.set("universal")
    platforms.set(listOf("android", "desktop", "server", "ios", "tvos", "xbox", "vita", "wii"))
    alsoBuildJar.set(false)
}
dependencies { testImplementation("junit:junit:4.13.2") }
