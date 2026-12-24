package com.notaglitch.antimatterfrontier;

import java.nio.charset.StandardCharsets;
import java.util.*;
import net.notaglitch.solarsim.api.*;
import net.notaglitch.solarsim.api.client.*;

/** The main version: {@link Reactors} runs the simulation, on servers too, and the lab shows it. The content itself is in common/data. */
public final class AntimatterFrontier implements SolarSimMod {
    static final int NIGHT = 0xFF0D1029, VIOLET = 0xFF7562C6, MAGENTA = 0xFFD85AF4, CYAN = 0xFF46D9FF, WHITE = 0xFFFFF5FF;
    private static final ModTheme THEME = new ModTheme(id("violet"), NIGHT, 0xFF1A1E42, VIOLET, WHITE, 0xFFC0B8E0, MAGENTA, NIGHT);

    private ModContext ctx;
    private ClientHandle client;
    private LabScreen lab;
    private Reactors reactors;
    /** the player's choices, all off at first */
    private final Set<String> options = new HashSet<>();

    static ModId id(String path) { return ModId.of("antimatter_frontier:" + path); }

    @Override public void onLoad(ModContext ctx) {
        this.ctx = ctx;
        reactors = new Reactors(ctx);
        client = ctx.client().orElse(null);
        if (client == null) return; // a dedicated server
        for (String o : LabScreen.OPTIONS) if ("on".equals(ctx.storage().getConfigString(o).orElse(""))) options.add(o);
        ModUi ui = client.ui();
        ModTexts words = client.texts();
        lab = new LabScreen(this, client, reactors);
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
        ctx.network().registerChannel(Reactors.NEWS, (channel, sender, payload) -> {
            if (sender.isEmpty()) news(new String(payload, StandardCharsets.UTF_8).split("\t"));
        });
        if (on("theme")) ui.setTheme(THEME);
        if (on("widget")) ui.registerHudWidget(new LabWidget(this, client));
    }

    /** what the host's reactors report */
    private void news(String[] line) {
        String key = "news." + line[0];
        if (!client.texts().has(key)) return;
        client.ui().toast(client.texts().get(key, (Object[]) Arrays.copyOfRange(line, 1, line.length)));
        if (line[0].equals("breach")) client.audio().playSfx(id("sfx/annihilation.ogg"), 1);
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
