package com.notaglitch.antimatterfrontier;

/** The rules of the reactors, as plain numbers. */
final class Containment {
    enum Mode {
        STANDBY(-6, -0.5, 0), STEADY(-3, 0, 0), OVERDRIVE(4, 1, 1);

        /** a day's change in heat, what it adds to the output of a ring, and the volatiles each ring level burns for that */
        final double heat, output, fuel;

        Mode(double heat, double output, double fuel) {
            this.heat = heat;
            this.output = output;
            this.fuel = fuel;
        }
    }

    /** heat is 0 to 100; above this the rings can breach */
    static final double SAFE_HEAT = 50;
    /** what a ring level makes a day, as in data/buildings/containment_ring.json */
    static final double RING_OUTPUT = 0.6;
    /** days the wave of a breach pushes craft away */
    static final double WAVE_DAYS = 20;

    private Containment() {}

    /** how much antimatter is held safely */
    static double capacity(int ringLevels) { return 40 + 60.0 * ringLevels; }

    /** what a day in this mode does to the heat, and overfilled traps add to it */
    static double heatAfter(double heat, Mode mode, int ringLevels, double stock) {
        double change = mode.heat;
        if (ringLevels > 0) change += Math.min(10, 5 * overflow(ringLevels, stock) / capacity(ringLevels));
        return Math.max(0, Math.min(100, heat + change));
    }

    static double overflow(int ringLevels, double stock) { return Math.max(0, stock - capacity(ringLevels)); }

    /** what escapes in a day: a twentieth of what doesn't fit */
    static double leak(int ringLevels, double stock) { return overflow(ringLevels, stock) / 20; }

    /** the chance of a breach in a day, 0 to 0.2 */
    static double breachChance(double heat, int ringLevels) {
        if (ringLevels <= 0 || heat <= SAFE_HEAT) return 0;
        double over = (heat - SAFE_HEAT) / (100 - SAFE_HEAT);
        return 0.2 * over * over;
    }

    /** what the mode adds to a world's own production of antimatter in a day */
    static double extraOutput(Mode mode, int level) {
        return RING_OUTPUT * mode.output * level;
    }

    /** the volatiles it burns for that, in a day */
    static double extraFuel(Mode mode, int level) { return mode.fuel * level; }
}
