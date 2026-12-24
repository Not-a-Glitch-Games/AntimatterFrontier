package com.notaglitch.antimatterfrontier;

import net.notaglitch.solarsim.api.ModId;
import net.notaglitch.solarsim.api.client.*;

/** A small way into the lab from the map. */
record LabWidget(AntimatterFrontier mod, ClientHandle client) implements ModHudWidget {
    static final ModId ID = AntimatterFrontier.id("lab_button");

    @Override public ModId id() { return ID; }
    @Override public Anchor anchor() { return Anchor.TOP_RIGHT; }
    @Override public float widthDp() { return 56; }
    @Override public float heightDp() { return 56; }

    @Override public void render(ModCanvas c, float x, float y, float w, float h, float density) {
        c.drawCircle(x + w / 2, y + h / 2, w / 2, 0xD00D1029, true, 0);
        Reactor.draw(c, x + w / 2, y + h / 2, w * 0.38f, client.accessibility().reduceMotion() ? 0 : System.nanoTime() / 1e9 % 3600);
    }

    @Override public boolean onTap(float localX, float localY, float w, float h) {
        mod.openLab();
        return true;
    }
}
