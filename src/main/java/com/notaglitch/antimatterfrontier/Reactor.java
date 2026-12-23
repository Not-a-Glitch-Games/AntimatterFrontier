package com.notaglitch.antimatterfrontier;

import static com.notaglitch.antimatterfrontier.AntimatterFrontier.*;

import net.notaglitch.solarsim.api.client.ModCanvas;

/** The containment ring, computed for each moment. */
final class Reactor {
    private Reactor() {}

    static void draw(ModCanvas c, float cx, float cy, float r, double time) {
        for (int i = 5; i > 0; i--) c.drawCircle(cx, cy, r * 0.07f * i * (1 + 0.08f * (float) Math.sin(time * 2)), 0x30D85AF4, true, 0);
        c.drawCircle(cx, cy, r * 0.1f, WHITE, true, 0);
        c.drawCircle(cx, cy, r, VIOLET, false, r * 0.09f);
        for (int i = 0; i < 12; i++) { // the magnets light up as a beam goes by
            double a = Math.PI * i / 6, lit = Math.pow(0.5 + 0.5 * Math.cos(a - time * 2), 6);
            float x = (float) Math.cos(a), y = (float) Math.sin(a);
            c.drawLine(cx + x * r * 0.9f, cy + y * r * 0.9f, cx + x * r * 1.12f, cy + y * r * 1.12f, blend(VIOLET, WHITE, lit), r * 0.08f);
        }
        beam(c, cx, cy, r, time * 2, CYAN);
        beam(c, cx, cy, r, -time * 2 + Math.PI, MAGENTA);
        for (int arm = 0; arm < 3; arm++) { // caught particles spiral in: r = e^(-kt)
            float px = 0, py = 0;
            for (int i = 0; i <= 26; i++) {
                double t = i * 0.16, a = t + arm * Math.PI * 2 / 3 + time * 0.6;
                float k = r * 0.78f * (float) Math.exp(-0.42 * t), x = cx + k * (float) Math.cos(a), y = cy + k * (float) Math.sin(a);
                if (i > 0) c.drawLine(px, py, x, y, blend(VIOLET, CYAN, i / 26.0), Math.max(1, r * 0.018f));
                px = x;
                py = y;
            }
        }
    }

    private static void beam(ModCanvas c, float cx, float cy, float r, double a, int color) {
        for (int i = 0; i < 7; i++) {
            double b = a - Math.signum(a) * i * 0.09;
            c.drawCircle(cx + r * (float) Math.cos(b), cy + r * (float) Math.sin(b), r * 0.05f * (1 - i / 8f), color & 0xFFFFFF | (255 - i * 32) << 24, true, 0);
        }
    }

    static int blend(int a, int b, double t) {
        int out = 0;
        for (int s = 0; s < 32; s += 8) out |= (int) Math.round((a >>> s & 255) + ((b >>> s & 255) - (a >>> s & 255)) * t) << s;
        return out;
    }
}
