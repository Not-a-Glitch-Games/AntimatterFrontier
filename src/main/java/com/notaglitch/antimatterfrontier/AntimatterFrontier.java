package com.notaglitch.antimatterfrontier;

import java.util.*;
import net.notaglitch.solarsim.api.*;
import net.notaglitch.solarsim.api.client.*;

/** Everything that changes the game is in data/, so consoles and Apple devices have it too. This adds the lab, where Java runs. */
public final class AntimatterFrontier implements SolarSimMod {
    static final int NIGHT = 0xFF0D1029, VIOLET = 0xFF7562C6, MAGENTA = 0xFFD85AF4, CYAN = 0xFF46D9FF, WHITE = 0xFFFFF5FF;
    private static final ModTheme THEME = new ModTheme(id("violet"), NIGHT, 0xFF1A1E42, VIOLET, WHITE, 0xFFC0B8E0, MAGENTA, NIGHT);

    private ModContext ctx;
    private ClientHandle client;
    private LabScreen lab;
    /** the player's choices, all off at first */
    private final Set<String> options = new HashSet<>();

    static ModId id(String path) { return ModId.of("antimatter_frontier:" + path); }

    @Override public void onLoad(ModContext ctx) {
        this.ctx = ctx;
        client = ctx.client().orElse(null);
        if (client == null) return; // a dedicated server
        for (String o : LabScreen.OPTIONS) if ("on".equals(ctx.storage().getConfigString(o).orElse(""))) options.add(o);
        ModUi ui = client.ui();
        ModTexts words = client.texts();
        lab = new LabScreen(this, client);
        ui.addMenuButton(new ModMenuButton(id("tab"), GameScreen.GAME, words.get("tab"), "", this::openLab));
        ui.registerInput(new ModInputAction(id("open"), words.get("action.open"), ModInputAction.Scope.MAPS,
                ModKeys.function(9), ModInputAction.PadButton.P1, false, this::openLab, null));
        ui.registerBodyAction(new ModActionButton() {
            @Override public ModId id() { return AntimatterFrontier.id("planet"); }
            @Override public String label() { return words.get("tab"); }
            @Override public int accentArgb() { return MAGENTA; }
            @Override public boolean visibleForBody(int systemId, int bodyIndex) { return bodyIndex >= 0; }
            @Override public void onClick(int systemId, int bodyIndex) { openLab(); }
        });
        ui.registerMapOverlay(new FieldLines(this));
        if (on("theme")) ui.setTheme(THEME);
        if (on("widget")) ui.registerHudWidget(new LabWidget(this, client));
    }

    void openLab() { client.ui().openScreen(lab); }

    boolean on(String option) { return options.contains(option); }

    void set(String option, boolean on) {
        if (on) options.add(option);
        else options.remove(option);
        ctx.storage().putConfigString(option, on ? "on" : "off");
        ModUi ui = client.ui();
        if (option.equals("theme")) ui.setTheme(on ? THEME : null);
        if (option.equals("widget")) {
            if (on) ui.registerHudWidget(new LabWidget(this, client));
            else ui.unregisterHudWidget(LabWidget.ID);
        }
    }
}
