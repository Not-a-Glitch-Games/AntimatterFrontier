package com.notaglitch.antimatterfrontier;

import static org.junit.Assert.*;

import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import net.notaglitch.solarsim.api.asset.VisualDef;
import net.notaglitch.solarsim.api.registry.*;
import org.junit.Test;

/** The data both flavors use, as it is in this one: under this flavor's own id. */
public class SharedDataTest {
    private static final String MOD = "antimatter_frontier_shared";
    private static final Path OWN = Path.of("build/own-data");

    private static List<Path> files(String folder) throws Exception {
        try (var all = Files.walk(OWN.resolve(folder))) { return all.filter(p -> p.toString().endsWith(".json")).toList(); }
    }

    @Test public void everyIdIsKnown() throws Exception {
        Set<String> defined = new HashSet<>();
        Pattern id = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\""), ours = Pattern.compile("\"(antimatter_frontier[^:\"]*:[^\"]+)\"");
        for (Path p : files("data")) for (Matcher m = id.matcher(Files.readString(p)); m.find(); ) defined.add(m.group(1));
        for (Path p : files("data")) for (Matcher m = ours.matcher(Files.readString(p)); m.find(); ) {
            assertTrue(p + " " + m.group(1), m.group(1).startsWith(MOD + ":"));
            assertTrue(p + " " + m.group(1), defined.contains(m.group(1)));
        }
    }

    @Test public void everyVisualHasItsFiles() throws Exception {
        for (Path p : files("data/visuals")) for (VisualDef v : VisualDef.parse(Files.readString(p), MOD))
            for (String f : v.files()) assertTrue(v.target() + " " + f, Files.isRegularFile(OWN.resolve("assets").resolve(f)));
    }

    @Test public void theGameModesLoad() throws Exception {
        for (Path p : files("data/gamemodes")) {
            GameModeDef mode = RegistryJsonLoader.parseGameMode(Files.readString(p), MOD);
            assertFalse(mode.name() + " can be lost", mode.defeat().isEmpty());
            for (var rule : mode.rules().only()) assertTrue(Files.isRegularFile(OWN.resolve("data/rules/" + rule.path() + ".json")));
        }
    }
}
