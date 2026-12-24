import net.notaglitch.solarsim.gradle.SolarSimModExtension

plugins {
    id("net.notaglitch.solarsim.mod") version "0.1.2-0.8.8c8.7-snapshot3" apply false
}

// what both flavors have in common; common/ holds the data, art and sound they share
subprojects {
    apply(plugin = "net.notaglitch.solarsim.mod")
    group = "net.notaglitch.solarsim.antimatterfrontier"
    version = "0.3.0"
    configure<SolarSimModExtension> {
        modVersion.set("0.3.0")
        sdkVersion.set("0.1.2-0.8.8c8.7-snapshot3")
        minGameVersion.set("0.8.8c8.7-snapshot3")
        side.set("universal")
        authors.set(listOf("Not a Glitch Studios"))
        alsoBuildJar.set(false)
    }
    dependencies {
        add("testImplementation", "junit:junit:4.13.2")
        add("testImplementation", "net.notaglitch.solarsim:solarsim-api:0.1.2-0.8.8c8.7-snapshot3")
    }
}
