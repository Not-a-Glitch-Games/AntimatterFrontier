package com.notaglitch.antimatterfrontier;

import static com.notaglitch.antimatterfrontier.AntimatterFrontier.id;

import com.notaglitch.antimatterfrontier.Containment.Mode;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.notaglitch.solarsim.api.*;
import net.notaglitch.solarsim.api.event.EventPriority;
import net.notaglitch.solarsim.api.event.ServerEvents.PlayerReadyEvent;
import net.notaglitch.solarsim.api.event.SimulationEvents.*;
import net.notaglitch.solarsim.api.server.CommandContext;
import net.notaglitch.solarsim.api.sim.*;
import net.notaglitch.solarsim.api.sim.SimulationSystems.CombatResult;

/**
 * Runs the containment rings of the open galaxy, and what antimatter does for ships, fleets and diplomacy. In co-op only
 * the host's copy changes anything, and only it has what a mod saves with the galaxy. The others send it their orders,
 * and it sends them how the reactors are doing and the news.
 */
final class Reactors {
    static final ModId ANTIMATTER = id("antimatter"), RING = id("containment_ring"), DRIVES = id("antimatter_drives");
    static final ModId ORDERS = id("orders"), STATE = id("state"), NEWS = id("news");
    private static final ModId VOLATILES = ModId.of("solarsim:volatiles"), CREDITS = ModId.of("solarsim:credits"), WAVE = id("wave");
    /** a fleet is armed with antimatter from this stock on, so that a war never empties the traps */
    static final double WARHEAD_RESERVE = 20;
    static final double RAID_COST = 3;

    private final ModContext ctx;
    private final SimulationHandle sim;
    /** what the host last said, for a player who joined */
    private Shared told = new Shared(Mode.STEADY, 0, 0);

    /** what is saved with the galaxy */
    record Shared(Mode mode, double heat, int breaches) {
        byte[] bytes() { return (mode + " " + heat + " " + breaches).getBytes(StandardCharsets.UTF_8); }

        static Shared read(byte[] sent) {
            String[] part = new String(sent, StandardCharsets.UTF_8).split(" ");
            return new Shared(modeOf(part[0]), Double.parseDouble(part[1]), Integer.parseInt(part[2]));
        }
    }

    Reactors(ModContext ctx) {
        this.ctx = ctx;
        sim = ctx.simulation().orElseThrow();

        ctx.events().subscribe(DayElapsedEvent.class, e -> day(e.galaxy, e.empire));
        ctx.events().subscribe(CraftArrivedEvent.class, e -> {
            if (e.body == null && drives(e.empire) && sim.replaces(SimulationSystems.JUMP_DAYS)) e.empire.consumeResource(ANTIMATTER, 1);
        });
        // last, so that nothing is spent on what another mod stops
        ctx.events().subscribe(CombatClashEvent.class, EventPriority.HIGHEST, e -> sim.empire().ifPresent(me -> {
            boolean ours = me.name().equals(e.attackerName) || me.name().equals(e.defenderName);
            if (ours && !e.isCancelled() && armed(me) && sim.replaces(SimulationSystems.COMBAT)) me.consumeResource(ANTIMATTER, 1);
        }));
        ctx.events().subscribe(PirateRaidEvent.class, EventPriority.HIGHEST, e -> {
            if (!e.isCancelled() && sim.authoritative()) sim.empire().ifPresent(me -> guard(me, e));
        });

        sim.replace(SimulationSystems.JUMP_DAYS, "Starships jump 40% faster with Antimatter Drives. Each jump burns 1 antimatter",
                (in, vanilla) -> drives(in.empire()) ? Math.max(0.1, vanilla.get() * 0.6) : vanilla.get());
        sim.replace(SimulationSystems.COMBAT, "Your fleet does 50% more damage while you hold 20 antimatter. Each day of fighting uses 1",
                (in, vanilla) -> {
                    CombatResult r = vanilla.get();
                    return armed(in.empire()) ? new CombatResult(r.yourLosses(), Math.min(in.theirFleet(), r.theirLosses() * 1.5), r.siegeChange()) : r;
                });
        sim.replace(SimulationSystems.ATTITUDE, "Other civilizations distrust you more, the more antimatter you hold",
                (in, vanilla) -> Math.max(-100, vanilla.get() - Math.min(20, in.empire().resource(ANTIMATTER) / 25)));

        sim.onScheduled("wave_over", day -> sim.galaxy().ifPresent(this::endWave));
        ctx.network().registerChannel(ORDERS, (channel, sender, payload) -> {
            if (payload.length == 1 && payload[0] >= 0 && payload[0] < Mode.values().length) setMode(Mode.values()[payload[0]]);
        });
        ctx.network().registerChannel(STATE, (channel, sender, payload) -> {
            if (sender.isEmpty()) told = Shared.read(payload);
        });
        ctx.events().subscribe(PlayerReadyEvent.class, e -> sim.galaxy().ifPresent(g -> e.player.sendPacket(STATE, shared(g).bytes())));
        ctx.commands().register("antimatter", "Shows or sets how the antimatter reactors run", "/antimatter [standby|steady|overdrive]", false, this::command);
    }

    // ---- what the lab shows

    /** the reactors as they are now, or empty without a galaxy */
    record Status(Mode mode, double heat, int rings, double stock, int breaches) {
        double capacity() { return Containment.capacity(rings); }
        double risk() { return Containment.breachChance(heat, rings); }
    }

    Optional<Status> status() {
        GalaxyHandle g = sim.galaxy().orElse(null);
        EmpireHandle me = sim.empire().orElse(null);
        if (g == null || me == null) return Optional.empty();
        Shared now = sim.authoritative() ? shared(g) : told;
        return Optional.of(new Status(now.mode(), now.heat(), rings(me), me.resource(ANTIMATTER), now.breaches()));
    }

    /** From any player: the host, who may be this one, does it. */
    void order(Mode mode) { ctx.network().sendToServer(ORDERS, new byte[]{(byte) mode.ordinal()}); }

    // ---- the host's side

    private void setMode(Mode mode) {
        GalaxyHandle g = sim.galaxy().orElse(null);
        EmpireHandle me = sim.empire().orElse(null);
        if (g == null || me == null || !sim.authoritative() || mode(g) == mode) return;
        g.setMetadata("mode", mode.name());
        run(me, mode);
        tell(g);
        news(mode.name().toLowerCase(Locale.ROOT));
    }

    private void day(GalaxyHandle g, EmpireHandle me) {
        Mode mode = mode(g);
        int rings = rings(me);
        if (mode == Mode.OVERDRIVE && rings > 0 && me.resource(VOLATILES) < rings) {
            setMode(mode = Mode.STEADY);
            news("starved");
        }
        double stock = me.resource(ANTIMATTER), leak = Containment.leak(rings, stock);
        if (leak > 0) me.addResource(ANTIMATTER, -leak);
        double heat = Containment.heatAfter(number(g, "heat"), mode, rings, stock), before = number(g, "heat");
        if (heat > Containment.SAFE_HEAT && before <= Containment.SAFE_HEAT && rings > 0) news("hot");
        double risk = Containment.breachChance(heat, rings);
        if (risk > 0 && sim.random("containment").chance(risk)) {
            breach(g, me);
            return;
        }
        g.setMetadata("heat", Double.toString(heat));
        run(me, mode);
        if (heat != before) tell(g);
    }

    /** The most built-up ring world loses a ring and some of its people, and a wave pushes craft away from it for a while. */
    private void breach(GalaxyHandle g, EmpireHandle me) {
        ColonyHandle at = Collections.max(me.colonies(), Comparator.comparingInt(c -> c.buildingLevel(RING)));
        double lost = me.resource(ANTIMATTER) * 0.35;
        me.addResource(ANTIMATTER, -lost);
        at.setBuildingLevel(RING, at.buildingLevel(RING) - 1);
        at.addPopulation(-at.population() * 0.08);
        at.setMorale(Math.max(0, at.morale() - 0.25));
        endWave(g);
        g.setForceField(new ForceField(WAVE, at.systemId(), at.bodyName(), 0, 0, -40, 0, 60));
        g.setMetadata("wave", Integer.toString(at.systemId()));
        sim.schedule("wave_over", me.day() + Containment.WAVE_DAYS, 0);
        g.setMetadata("heat", "0");
        g.setMetadata("mode", Mode.STANDBY.name());
        g.setMetadata("breaches", Integer.toString((int) number(g, "breaches") + 1));
        run(me, Mode.STANDBY);
        tell(g);
        news("breach", at.bodyName(), Long.toString(Math.round(lost)));
    }

    private void endWave(GalaxyHandle g) {
        g.metadata("wave").ifPresent(system -> g.removeForceField(Integer.parseInt(system), WAVE));
        g.setMetadata("wave", null);
    }

    private void guard(EmpireHandle me, PirateRaidEvent e) {
        boolean ringed = me.colonies().stream().anyMatch(c -> c.systemId() == e.system.id() && c.buildingLevel(RING) > 0);
        if (!ringed || !me.consumeResource(ANTIMATTER, RAID_COST)) return;
        e.cancel("Driven off by a Containment Ring");
        news("raid", e.system.name());
    }

    /** Sets what each ring world makes on top of its rings. Rings that can't pay their upkeep make nothing to hold back or boost. */
    private void run(EmpireHandle me, Mode mode) {
        boolean paid = me.resource(CREDITS) > 0 && me.resource(VOLATILES) > 0;
        for (ColonyHandle c : me.colonies()) {
            int level = paid ? c.buildingLevel(RING) : 0;
            c.setCustomDailyRate(ANTIMATTER, Containment.extraOutput(mode, level));
            c.setCustomDailyRate(VOLATILES, -Containment.extraFuel(mode, level));
        }
    }

    private void command(CommandContext c) {
        Status s = status().orElse(null);
        if (s == null) {
            c.error("There is no galaxy with a civilization open");
            return;
        }
        if (!c.args().isEmpty()) {
            Mode wanted = Arrays.stream(Mode.values()).filter(m -> m.name().equalsIgnoreCase(c.args().get(0))).findFirst().orElse(null);
            if (wanted == null) {
                c.error("Use /antimatter, or /antimatter with standby, steady or overdrive");
                return;
            }
            setMode(wanted);
            s = status().orElse(s);
        }
        c.reply(String.format(Locale.ROOT, "Reactors: %s. Antimatter %.0f of %.0f, heat %.0f%%, breach risk %.1f%% a day, breaches so far %d",
                s.mode().name().toLowerCase(Locale.ROOT), s.stock(), s.capacity(), s.heat(), s.risk() * 100, s.breaches()));
    }

    private void tell(GalaxyHandle g) { ctx.network().broadcastToAll(STATE, shared(g).bytes()); }

    /** a key of the lab's words and what goes into it: each player reads it in their own language */
    private void news(String key, String... details) {
        String line = details.length == 0 ? key : key + "\t" + String.join("\t", details);
        ctx.network().broadcastToAll(NEWS, line.getBytes(StandardCharsets.UTF_8));
    }

    static int rings(EmpireHandle me) { return me.colonies().stream().mapToInt(c -> c.buildingLevel(RING)).sum(); }

    private static boolean drives(EmpireHandle me) { return me.hasTech(DRIVES) && me.resource(ANTIMATTER) >= 1; }

    private static boolean armed(EmpireHandle me) { return me.resource(ANTIMATTER) >= WARHEAD_RESERVE; }

    private static Shared shared(GalaxyHandle g) { return new Shared(mode(g), number(g, "heat"), (int) number(g, "breaches")); }

    private static Mode mode(GalaxyHandle g) { return modeOf(g.metadata("mode").orElse("")); }

    private static Mode modeOf(String name) {
        for (Mode m : Mode.values()) if (m.name().equals(name)) return m;
        return Mode.STEADY;
    }

    private static double number(GalaxyHandle g, String key) { return g.metadata(key).map(Double::parseDouble).orElse(0.0); }
}
