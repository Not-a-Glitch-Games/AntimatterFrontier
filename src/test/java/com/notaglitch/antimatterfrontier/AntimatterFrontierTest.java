package com.notaglitch.antimatterfrontier;

import static org.junit.Assert.*;

import java.nio.file.*;
import java.util.*;
import net.notaglitch.solarsim.api.asset.VisualDef;
import net.notaglitch.solarsim.api.json.ModJson;
import org.junit.Test;

public class AntimatterFrontierTest {
    private static final Path RES = Path.of("src/main/resources");

    @Test public void energyAndSpeed() {
        assertEquals(179.75, Physics.joules(1) / 1e12, 0.01);
        assertEquals(42.96, Physics.kilotons(1), 0.01);
        assertEquals(0, Physics.topSpeed(0), 0);
        assertTrue(Physics.topSpeed(3) > 0.6 && Physics.topSpeed(1e9) < 1);
    }

    @Test public void everyLanguageHasEveryText() throws Exception {
        Map<String, Object> english = ModJson.parseObject(Files.readString(RES.resolve("assets/lang/en_us.json")));
        try (var files = Files.list(RES.resolve("assets/lang"))) {
            for (Path p : files.toList()) {
                Map<String, Object> other = ModJson.parseObject(Files.readString(p));
                assertEquals(p.toString(), english.keySet(), other.keySet());
                for (String k : english.keySet()) for (int i = 0; i < 2; i++)
                    assertEquals(p + " " + k, english.get(k).toString().contains("{" + i + "}"), other.get(k).toString().contains("{" + i + "}"));
            }
        }
    }

    @Test public void everyVisualHasItsFiles() throws Exception {
        try (var files = Files.list(RES.resolve("data/visuals"))) {
            for (Path p : files.toList()) for (VisualDef v : VisualDef.parse(Files.readString(p), "antimatter_frontier"))
                for (String f : v.files()) assertTrue(v.target() + " " + f, Files.isRegularFile(RES.resolve("assets").resolve(f)));
        }
    }
}
