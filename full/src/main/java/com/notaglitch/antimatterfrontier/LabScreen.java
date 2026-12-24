package com.notaglitch.antimatterfrontier;

import static com.notaglitch.antimatterfrontier.AntimatterFrontier.*;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.notaglitch.solarsim.api.ModId;
import net.notaglitch.solarsim.api.client.*;
import net.notaglitch.solarsim.api.client.UiLayout.ButtonStyle;

/** What antimatter does, with sliders to try it. */
final class LabScreen implements CustomScreen {
    static final List<String> OPTIONS = List.of("theme", "widget", "overlay");
    private static final ModId FONT = AntimatterFrontier.id("fonts/frontier.ttf");
    private final AntimatterFrontier mod;
    private final ClientHandle client;
    private final Reactors reactors;
    private final ModTexts words;
    private float grams = 1, fuel = 3;
    private boolean music;

    LabScreen(AntimatterFrontier mod, ClientHandle client, Reactors reactors) {
        this.mod = mod;
        this.client = client;
        this.reactors = reactors;
        words = client.texts();
    }

    @Override public ModId id() { return AntimatterFrontier.id("lab"); }
    @Override public String title() { return words.get("lab.title"); }
    @Override public Transition transition() { return Transition.SLIDE; }

    @Override public void onOpen() { play("contained", 0.6f); }

    @Override public void onClose() {
        if (music) client.audio().stopMusic();
        music = false;
    }

    @Override public void build(UiLayout u) {
        u.text(words.get("lab.intro"));
        reactors.status().ifPresent(now -> u.card(k -> control(k, now)));
        u.columns(280, List.of(c -> c.card(this::ring), c -> c.card(this::ship)));
        u.columns(280, List.of(c -> c.card(this::blast), c -> c.card(this::look)));
        u.card(k -> {
            k.heading(words.get("start.title"));
            for (int i = 1; i <= 4; i++) k.text(words.get("start." + i));
        });
    }

    private void control(UiLayout k, Reactors.Status now) {
        k.heading(words.get("control.title"));
        if (now.rings() == 0) k.text(words.get("control.none"));
        k.progress(words.get("control.stock", number(now.stock()), number(now.capacity())), (float) Math.min(1, now.stock() / now.capacity()));
        k.progress(words.get("control.heat", number(now.heat())), (float) now.heat() / 100);
        k.text(words.get("control.risk", number(now.risk() * 100), now.breaches()));
        k.columns(180, Arrays.stream(Containment.Mode.values()).<Consumer<UiLayout>>map(m -> c -> {
            String name = "mode." + m.name().toLowerCase(Locale.ROOT);
            c.button(name, words.get(name), new ButtonStyle(words.get(name + ".text"), m == now.mode(), now.rings() > 0), () -> reactors.order(m));
        }).toList());
    }

    private void ring(UiLayout k) {
        k.heading(words.get("ring.title"));
        k.canvas("ring", 170, words.get("ring.title"), (c, x, y, w, h, d) -> {
            Reactor.draw(c, x + w / 2, y + h / 2 - 8 * d, h * 0.36f, time());
            String law = "E = MC²";
            c.drawText(law, x + w / 2 - c.measureText(law, 15 * d, FONT) / 2, y + h - 4 * d, 15 * d, CYAN, FONT);
        }, null);
        k.text(words.get("ring.text"));
    }

    private void ship(UiLayout k) {
        double speed = Physics.topSpeed(fuel);
        k.heading(words.get("ship.title"));
        k.canvas("ship", 170, words.get("ship.title"), (c, x, y, w, h, d) -> {
            for (int i = 0; i < 40; i++) { // stars go by faster, and stretch, with the speed; spread by the golden ratio
                double depth = 0.3 + 0.7 * (i * 0.618034 % 1), at = (i * 0.754878 - time() * speed * depth * 0.8) % 1;
                float sx = x + (float) (at < 0 ? at + 1 : at) * w, sy = y + (i + 0.5f) / 40 * h;
                c.drawLine(sx, sy, Math.min(x + w, sx + (float) (1 + 26 * speed * depth) * d), sy, Reactor.blend(0xFF30365E, WHITE, depth * 0.8), d);
            }
            c.drawShip(AntimatterFrontier.id("antimatter_cruiser"), x + w / 2, y + h / 2, 0, 6);
        }, null);
        k.slider("fuel", words.get("ship.ratio", number(fuel)), fuel, 0.5f, 20, 0.5f, v -> fuel = v);
        k.text(words.get("ship.speed", number(speed * 100)));
    }

    private void blast(UiLayout k) {
        k.heading(words.get("blast.title"));
        k.slider("grams", words.get("blast.amount", number(grams)), grams, 0.1f, 10, 0.1f, v -> grams = v);
        k.text(words.get("blast.energy", number(Physics.joules(grams) / 1e12), number(Physics.kilotons(grams))));
        k.button("fire", words.get("blast.fire"), ButtonStyle.PRIMARY, () -> client.ui().showDialog(ModDialog.confirm(
                AntimatterFrontier.id("confirm"), words.get("blast.confirm", number(grams)), words.get("blast.safe"), words.get("blast.fire"), this::fire, words.get("cancel"))));
    }

    private void fire() {
        play("annihilation", 1);
        client.visuals().playEffect(AntimatterFrontier.id("annihilation"), client.screenWidth() / 2, client.screenHeight() / 2);
        client.ui().toast(words.get("blast.done", number(Physics.kilotons(grams))));
    }

    private void look(UiLayout k) {
        k.heading(words.get("look.title"));
        k.button("drive", words.get("look.drive"), () -> play("drive", 1));
        k.button("contained", words.get("look.contained"), () -> {
            play("contained", 1);
            client.visuals().playEffect(AntimatterFrontier.id("contained"), client.screenWidth() / 2, client.screenHeight() / 2);
        });
        k.toggle("music", words.get("look.music"), music, on -> {
            music = on;
            if (on) client.audio().playMusic(AntimatterFrontier.id("music/frontier_loop.ogg"), true, 0.8f);
            else client.audio().stopMusic();
        });
        for (String option : OPTIONS)
            k.toggle(option, words.get("look." + option), mod.on(option), on -> mod.set(option, on));
    }

    private void play(String sound, float volume) { client.audio().playSfx(AntimatterFrontier.id("sfx/" + sound + ".ogg"), volume); }

    private double time() { return client.accessibility().reduceMotion() ? 0 : System.nanoTime() / 1e9 % 3600; }

    /** in the way the player's language writes it */
    private String number(double v) {
        Locale l = Locale.forLanguageTag(words.language().replace('_', '-'));
        return String.format(l, v == Math.rint(v) || v >= 100 ? "%,.0f" : "%,.1f", v);
    }
}
