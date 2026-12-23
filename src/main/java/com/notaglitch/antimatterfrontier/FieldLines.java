package com.notaglitch.antimatterfrontier;

import net.notaglitch.solarsim.api.ModId;
import net.notaglitch.solarsim.api.client.*;

/** Logarithmic spirals across the galaxy map. Only for looks, and off until the player turns them on. */
record FieldLines(AntimatterFrontier mod) implements MapOverlayLayer {
    @Override public ModId id() { return AntimatterFrontier.id("field_lines"); }
    @Override public String displayName() { return "Antimatter field lines"; }
    @Override public boolean isGalaxyMapLayer() { return true; }

    @Override public void renderGalaxyOverlay(ModCanvas c, float width, float height, float panX, float panY, float zoom) {
        if (!mod.on("overlay")) return;
        float ox = width / 2 - panX * zoom, oy = height / 2 - panY * zoom;
        for (int arm = 0; arm < 6; arm++) {
            float px = 0, py = 0;
            for (int i = 0; i <= 60; i++) {
                double t = i * 0.12, a = t + arm * Math.PI / 3, r = 30 * Math.exp(0.5 * t) * zoom;
                float x = ox + (float) (r * Math.cos(a)), y = oy + (float) (r * Math.sin(a));
                if (i > 0) c.drawLine(px, py, x, y, arm % 2 == 0 ? 0x50D85AF4 : 0x5046D9FF, 2);
                px = x;
                py = y;
            }
        }
    }
}
