plugins {
    id("net.notaglitch.solarsim.mod") version "0.1.2-0.8.8c8.7-snapshot2"
}
group = "net.notaglitch.solarsim.antimatterfrontier"
version = "0.2.1"
solarsim {
    modId.set("antimatter_frontier")
    modName.set("Antimatter Frontier")
    modVersion.set("0.2.1")
    sdkVersion.set("0.1.2-0.8.8c8.7-snapshot2")
    minGameVersion.set("0.8.8c8.7-snapshot2")
    side.set("universal")
    platforms.set(listOf("android", "desktop", "server", "ios", "tvos", "xbox", "vita", "wii"))
    entrypoint.set("com.notaglitch.antimatterfrontier.AntimatterFrontier")
    allowedPackages.set(listOf("com.notaglitch.antimatterfrontier"))
    description.set("Antimatter, a new species, a cruiser, a Containment Ring to build, and a lab to explore. Every picture, model and sound is computed.")
    authors.set(listOf("Not a Glitch Studios"))
    alsoBuildJar.set(false)
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("net.notaglitch.solarsim:solarsim-api:0.1.2-0.8.8c8.7-snapshot2")
}
// this SDK packages an old mod after a change to Java alone: it watches where the classes are, not what is in them
tasks.named("buildMod") {
    inputs.files(tasks.named("compileJava"), tasks.named("compileModDex"), tasks.named("generateModJson"))
}
