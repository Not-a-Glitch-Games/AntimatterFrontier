package com.notaglitch.antimatterfrontier;

/** The formulas behind the lab. */
final class Physics {
    static final double LIGHT_SPEED = 299_792_458, KILOTON = 4.184e12;
    /** exhaust speed of a pion rocket, as a part of light speed */
    static final double EXHAUST = 0.6;

    private Physics() {}

    /** E = mc², for the antimatter and as much matter */
    static double joules(double antimatterGrams) { return 2 * antimatterGrams / 1000 * LIGHT_SPEED * LIGHT_SPEED; }

    static double kilotons(double antimatterGrams) { return joules(antimatterGrams) / KILOTON; }

    /** the relativistic rocket equation: the part of light speed reached with this much fuel for each ton of ship */
    static double topSpeed(double fuelToShip) { return Math.tanh(EXHAUST * Math.log(1 + fuelToShip)); }
}
