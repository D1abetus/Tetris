package fi.tetris.peli;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The first page: the modes, statistics and settings. */
final class HomeScreen {
    static final int[] START_LEVELS = {1, 5, 10, 15};
    private static final String[] LOGO = {"   3    ", "6 33322 ", "6664422 ", "  441111"};

    private HomeScreen() {
    }

    static View build(final MainActivity app, boolean wide) {
        final Ui ui = app.ui;
        LinearLayout page = ui.column();
        page.setGravity(Gravity.CENTER_VERTICAL);
        page.setPadding(ui.dp(20), ui.dp(wide ? 12 : 20), ui.dp(20), ui.dp(wide ? 12 : 20));

        if (!wide) {
            page.addView(new Blocks.Picture(ui.context, LOGO), ui.size(Ui.FILL, ui.dp(104)));
        }
        TextView title = ui.heading(ui.t("title"), 34);
        title.setGravity(Gravity.CENTER);
        page.addView(title, Ui.margins(ui.size(Ui.FILL, Ui.WRAP), 0, ui.dp(8), 0, ui.dp(wide ? 8 : 18)));

        LinearLayout modes = wide ? ui.row() : ui.column();
        if (wide) {
            page.addView(line(ui), ui.size(Ui.FILL, ui.dp(1)));
        }
        for (Engine.Mode mode : Engine.Mode.values()) {
            if (wide) {
                modes.addView(mode(app, mode, true), Ui.margins(ui.share(1, Ui.FILL),
                        mode.ordinal() == 0 ? 0 : ui.dp(20), 0, 0, 0));
            } else {
                modes.addView(line(ui), ui.size(Ui.FILL, ui.dp(1)));
                modes.addView(mode(app, mode, false), ui.size(Ui.FILL, Ui.WRAP));
            }
        }
        page.addView(modes, ui.size(Ui.FILL, Ui.WRAP));

        page.addView(ui.buttons(
                ui.bordered(ui.t("stats"), new Runnable() {
                    @Override
                    public void run() {
                        app.sheets.stats(Engine.Mode.MARATHON);
                    }
                }),
                ui.bordered(ui.t("settings"), new Runnable() {
                    @Override
                    public void run() {
                        app.sheets.settings();
                    }
                })), Ui.margins(ui.size(Ui.FILL, Ui.WRAP), 0, ui.dp(4), 0, 0));

        ScrollView scroll = new ScrollView(ui.context);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        FrameLayout middle = new FrameLayout(ui.context);
        int most = ui.dp(wide ? 860 : 560);
        int width = Math.min(most, app.width());
        middle.addView(page, new FrameLayout.LayoutParams(width, Ui.FILL, Gravity.CENTER_HORIZONTAL));
        scroll.addView(middle);
        return scroll;
    }

    private static View line(Ui ui) {
        View v = new View(ui.context);
        v.setBackgroundColor(ui.theme.line);
        return v;
    }

    private static View mode(final MainActivity app, final Engine.Mode mode, boolean wide) {
        Ui ui = app.ui;
        LinearLayout box = ui.column();
        box.setPadding(0, ui.dp(16), 0, ui.dp(16));

        LinearLayout words = ui.column();
        words.addView(ui.heading(ui.t(mode.name()), 21));
        words.addView(ui.text(ui.t(mode + "About"), 15, ui.theme.mist, false));
        String best = best(app, mode);
        if (best != null) {
            words.addView(ui.text(ui.t("record") + " " + best, 15, ui.theme.text, false));
        }
        TextView play = ui.primary(ui.t(app.store.hasGame(mode) ? "resume" : "play"), new Runnable() {
            @Override
            public void run() {
                app.openGame(mode);
            }
        });
        play.setMinWidth(ui.dp(104));
        play.setContentDescription(play.getText() + ", " + ui.t(mode.name()));

        View levels = null;
        if (mode == Engine.Mode.MARATHON) {
            String[] labels = new String[START_LEVELS.length];
            int chosen = 0;
            for (int i = 0; i < labels.length; i++) {
                labels[i] = wide ? String.valueOf(START_LEVELS[i]) : ui.texts.get("levelN", START_LEVELS[i]);
                if (START_LEVELS[i] == app.store.startLevel()) {
                    chosen = i;
                }
            }
            View choice = ui.segments(labels, chosen, true, new Ui.Pick() {
                @Override
                public void pick(int index) {
                    app.store.setStartLevel(START_LEVELS[index]);
                    app.rebuild();
                }
            });
            levels = choice;
            if (wide) {
                LinearLayout named = ui.row();
                named.addView(ui.text(ui.t("level"), 15, ui.theme.mist, false));
                named.addView(choice, Ui.margins(ui.share(1, Ui.WRAP), ui.dp(12), 0, 0, 0));
                levels = named;
            }
        }

        if (wide) {
            box.addView(words, new LinearLayout.LayoutParams(Ui.FILL, 0, 1));
            if (levels != null) {
                box.addView(levels, Ui.margins(ui.size(Ui.FILL, Ui.WRAP), 0, ui.dp(8), 0, 0));
            }
            box.addView(play, Ui.margins(ui.size(Ui.FILL, Ui.WRAP), 0, ui.dp(12), 0, 0));
            return box;
        }
        LinearLayout top = ui.row();
        top.addView(words, ui.share(1, Ui.WRAP));
        top.addView(play, Ui.margins(ui.size(Ui.WRAP, Ui.WRAP), ui.dp(16), 0, 0, 0));
        box.addView(top, ui.size(Ui.FILL, Ui.WRAP));
        if (levels != null) {
            box.addView(levels, Ui.margins(ui.size(Ui.FILL, Ui.WRAP), 0, ui.dp(12), 0, 0));
        }
        return box;
    }

    private static String best(MainActivity app, Engine.Mode mode) {
        long v = app.store.stat(mode, mode == Engine.Mode.SPRINT ? "time" : "score");
        if (v == 0) {
            return null;
        }
        return mode == Engine.Mode.SPRINT ? app.ui.texts.exact(v) : app.ui.texts.number(v);
    }
}
