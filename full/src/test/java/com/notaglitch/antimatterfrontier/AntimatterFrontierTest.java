package com.notaglitch.antimatterfrontier;

import static com.notaglitch.antimatterfrontier.Containment.Mode.*;
import static org.junit.Assert.*;

import java.nio.file.*;
import java.util.*;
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

    @Test public void onlyHotRingsBreach() {
        assertEquals(0, Containment.breachChance(50, 5), 0);
        assertEquals(0, Containment.breachChance(100, 0), 0);
        assertEquals(0.05, Containment.breachChance(75, 1), 1e-9);
        assertEquals(0.2, Containment.breachChance(100, 1), 1e-9);
        double heat = 0;
        int days = 0;
        for (; Containment.breachChance(heat, 2) == 0; days++) heat = Containment.heatAfter(heat, OVERDRIVE, 2, 0);
        assertEquals("days of overdrive before there is any risk", 13, days);
        assertTrue(Containment.heatAfter(heat, STANDBY, 2, 0) < Containment.heatAfter(heat, STEADY, 2, 0));
        for (int i = 0; i < 1000; i++) heat = Containment.heatAfter(heat, i % 3 == 0 ? STANDBY : OVERDRIVE, 1, 1e9);
        assertEquals("never above 100", 100, heat, 0);
    }

    @Test public void whatDoesntFitLeaksAway() {
        assertEquals(0, Containment.leak(1, 100), 0);
        assertEquals(5, Containment.leak(1, 200), 1e-9);
        assertEquals("without rings nothing heats up", 0, Containment.heatAfter(0, STEADY, 0, 1e6), 0);
        assertTrue(Containment.heatAfter(10, STEADY, 1, 1000) > 10);
    }

    @Test public void theModesBuildOnTheRingInTheData() throws Exception {
        Map<String, Object> ring = ModJson.parseObject(Files.readString(Path.of("../common/data/buildings/containment_ring.json")));
        assertEquals(Containment.RING_OUTPUT, ((Number) ModJson.getObject(ring, "dailyProduction").get("antimatter_frontier:antimatter")).doubleValue(), 0);
        assertTrue("standby never uses antimatter up", Containment.extraOutput(STANDBY, 3) + 3 * Containment.RING_OUTPUT > 0);
        assertEquals(0, Containment.extraFuel(STEADY, 3), 0);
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
}
