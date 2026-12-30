package fi.tetris.peli;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** The windows that open over a page. One is open at a time. */
final class Sheets {
    private final MainActivity app;
    private FrameLayout scrim;      // null when no window is open
    private ScrollView box;
    private Runnable whenClosed;    // what closing the window leads to, or null
    private Runnable reopen;        // builds the open window again after the page has changed
    private boolean locked;         // closes only with its own buttons

    private TextView updateText;    // in the update window only
    private boolean checking;
    private String latest = "";     // the newest version found

    Sheets(MainActivity app) {
        this.app = app;
    }

    private String t(String key) {
        return app.ui.t(key);
    }

    /* ---------- Opening and closing ---------- */

    boolean isOpen() {
        return scrim != null;
    }

    private void remove() {
        if (scrim != null) {
            app.root.removeView(scrim);
            app.coverPage(false);
        }
        scrim = null;
        box = null;
        updateText = null;
        checking = false;
        locked = false;
        whenClosed = null;
        reopen = null;
    }

    void close() {
        Runnable next = whenClosed;
        remove();
        if (next != null) {
            next.run();
        }
    }

    /** Closes the window without what would follow. */
    void dismiss() {
        remove();
    }

    /** The back button. */
    void back() {
        if (locked) {
            app.goHome();
        } else {
            close();
        }
    }

    /** After the theme, the language or the size of the screen has changed. */
    void rebuild() {
        if (reopen == null) {
            return;
        }
        final int y = box.getScrollY();
        reopen.run();
        final ScrollView now = box;
        now.post(new Runnable() {
            @Override
            public void run() {
                now.scrollTo(0, y);
            }
        });
    }

    /** Closing a window during a game leads back to the pause window. */
    private void open(String title, View[] parts, Runnable again) {
        Ui ui = app.ui;
        remove();
        reopen = again;
        whenClosed = app.inGame() ? new Runnable() {
            @Override
            public void run() {
                pause();
            }
        } : null;

        LinearLayout inside = ui.column();
        inside.setPadding(ui.dp(20), ui.dp(22), ui.dp(20), ui.dp(20));
        inside.addView(ui.heading(title, 25), Ui.margins(ui.size(Ui.FILL, Ui.WRAP), 0, 0, 0, ui.dp(10)));
        for (View part : parts) {
            ViewGroup.LayoutParams p = part.getLayoutParams();
            inside.addView(part, p != null ? p : ui.size(Ui.FILL, Ui.WRAP));
        }
        box = new ScrollView(ui.context);
        box.setBackground(ui.shape(ui.theme.sheet, 20));
        box.setClipToOutline(true);
        box.setElevation(ui.dp(12));
        box.setClickable(true); // touches inside do not reach the scrim
        box.addView(inside);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            box.setAccessibilityPaneTitle(title);
        }

        scrim = new FrameLayout(ui.context);
        scrim.setBackgroundColor(0xB304110F);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!locked) {
                    close();
                }
            }
        });
        scrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int side = ui.dp(16);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
                Math.min(ui.dp(420), app.width() - 2 * side), Ui.WRAP, Gravity.CENTER);
        p.topMargin = p.bottomMargin = side;
        scrim.addView(box, p);
        app.root.addView(scrim, new FrameLayout.LayoutParams(Ui.FILL, Ui.FILL));
        app.coverPage(true);
    }

    private void ask(final String title, final String text, final String action, final Runnable run) {
        open(t(title), new View[]{paragraph(t(text)), bottom(app.ui.plain(t("cancel"), closer()),
                app.ui.primary(t(action), run))}, new Runnable() {
            @Override
            public void run() {
                ask(title, text, action, run);
            }
        });
    }

    /* ---------- Parts ---------- */

    private Runnable closer() {
        return new Runnable() {
            @Override
            public void run() {
                close();
            }
        };
    }

    private View paragraph(String s) {
        TextView v = app.ui.text(s, 16, app.ui.theme.text, false);
        v.setLayoutParams(Ui.margins(app.ui.size(Ui.FILL, Ui.WRAP), 0, 0, 0, app.ui.dp(12)));
        return v;
    }

    private View bottom(View... buttons) {
        LinearLayout l = app.ui.buttons(buttons);
        l.setLayoutParams(Ui.margins(app.ui.size(Ui.FILL, Ui.WRAP), 0, app.ui.dp(12), 0, 0));
        return l;
    }

    /** A button of the full width, under another one. */
    private View stacked(View v, int above) {
        v.setLayoutParams(Ui.margins(app.ui.size(Ui.FILL, Ui.WRAP), 0, app.ui.dp(above), 0, 0));
        return v;
    }

    private View pair(String name, String value) {
        Ui ui = app.ui;
        LinearLayout l = ui.row();
        l.setPadding(0, ui.dp(4), 0, ui.dp(4));
        l.addView(ui.text(name, 16, ui.theme.text, false), ui.share(1, Ui.WRAP));
        l.addView(ui.text(value, 16, ui.theme.text, true));
        return l;
    }

    private View setting(String name, View control) {
        Ui ui = app.ui;
        LinearLayout l = ui.row();
        l.setMinimumHeight(ui.dp(60));
        l.addView(ui.text(name, 16, ui.theme.text, false), ui.share(1, Ui.WRAP));
        if (control != null) {
            l.addView(control, Ui.margins(ui.size(Ui.WRAP, Ui.WRAP), ui.dp(12), 0, 0, 0));
        }
        return l;
    }

    /* ---------- The game ---------- */

    void pause() {
        Ui ui = app.ui;
        Runnable resume = new Runnable() {
            @Override
            public void run() {
                remove();
                app.resumeGame();
            }
        };
        open(t("pause"), new View[]{
                stacked(ui.primary(t("resume"), resume), 4),
                stacked(ui.plain(t("new"), new Runnable() {
                    @Override
                    public void run() {
                        ask("newAsk", "newWarn", "startNew", new Runnable() {
                            @Override
                            public void run() {
                                remove();
                                app.newGame();
                            }
                        });
                    }
                }), 10),
                stacked(ui.plain(t("rules"), new Runnable() {
                    @Override
                    public void run() {
                        rules();
                    }
                }), 10),
                stacked(ui.plain(t("settings"), new Runnable() {
                    @Override
                    public void run() {
                        settings();
                    }
                }), 10),
                stacked(ui.plain(t("home"), new Runnable() {
                    @Override
                    public void run() {
                        app.goHome();
                    }
                }), 10)}, new Runnable() {
            @Override
            public void run() {
                pause();
            }
        });
        whenClosed = resume;
    }

    void rules() {
        List<View> parts = new ArrayList<>();
        for (String key : new String[]{"rule1", "rule2", "rule3", "gestures"}) {
            parts.add(paragraph(t(key)));
        }
        for (String key : new String[]{"gesture1", "gesture2", "gesture3", "gesture4"}) {
            TextView v = app.ui.text("•  " + t(key), 16, app.ui.theme.text, false);
            v.setPadding(app.ui.dp(6), 0, 0, app.ui.dp(8));
            parts.add(v);
        }
        parts.add(bottom(app.ui.plain(t("close"), closer())));
        open(t("rules"), parts.toArray(new View[0]), new Runnable() {
            @Override
            public void run() {
                rules();
            }
        });
    }

    void ended(final Engine game, final boolean record) {
        Ui ui = app.ui;
        List<View> parts = new ArrayList<>();
        if (record) {
            parts.add(paragraph(t("newRecord")));
        }
        boolean sprint = game.mode == Engine.Mode.SPRINT;
        parts.add(pair(t("score"), ui.texts.number(game.score())));
        parts.add(pair(t("lines"), String.valueOf(game.lines())));
        if (game.mode == Engine.Mode.MARATHON) {
            parts.add(pair(t("level"), String.valueOf(game.level())));
        }
        if (game.mode != Engine.Mode.ULTRA) {
            parts.add(pair(t("time"), sprint ? ui.texts.exact(game.elapsed()) : Texts.clock(game.elapsed())));
        }
        parts.add(bottom(ui.plain(t("home"), new Runnable() {
            @Override
            public void run() {
                app.goHome();
            }
        }), ui.primary(t("new"), new Runnable() {
            @Override
            public void run() {
                remove();
                app.newGame();
            }
        })));
        String title = game.end() == Engine.End.TOPPED_OUT ? "over" : sprint ? "finished" : "timeUp";
        open(t(title), parts.toArray(new View[0]), new Runnable() {
            @Override
            public void run() {
                ended(game, record);
            }
        });
        locked = true;
    }

    /* ---------- Statistics ---------- */

    void stats(final Engine.Mode mode) {
        Ui ui = app.ui;
        String[] names = new String[Engine.Mode.values().length];
        for (Engine.Mode m : Engine.Mode.values()) {
            names[m.ordinal()] = t(m.name());
        }
        List<View> parts = new ArrayList<>();
        View choice = ui.segments(names, mode.ordinal(), true, new Ui.Pick() {
            @Override
            public void pick(int index) {
                stats(Engine.Mode.values()[index]);
            }
        });
        choice.setLayoutParams(Ui.margins(ui.size(Ui.FILL, Ui.WRAP), 0, 0, 0, ui.dp(12)));
        parts.add(choice);
        parts.add(pair(t("played"), ui.texts.number(app.store.stat(mode, "played"))));
        if (mode == Engine.Mode.SPRINT) {
            long time = app.store.stat(mode, "time");
            parts.add(pair(t("bestTime"), time == 0 ? "–" : ui.texts.exact(time)));
        }
        parts.add(best(mode, "score", "bestScore"));
        parts.add(best(mode, "lines", "mostLines"));
        if (mode == Engine.Mode.MARATHON) {
            parts.add(best(mode, "level", "highestLevel"));
        }
        parts.add(bottom(ui.plain(t("close"), closer())));
        open(t("stats"), parts.toArray(new View[0]), new Runnable() {
            @Override
            public void run() {
                stats(mode);
            }
        });
    }

    private View best(Engine.Mode mode, String stat, String name) {
        long v = app.store.stat(mode, stat);
        return pair(t(name), v == 0 ? "–" : app.ui.texts.number(v));
    }

    /* ---------- Settings ---------- */

    void settings() {
        Ui ui = app.ui;
        List<View> parts = new ArrayList<>();
        parts.add(setting(t("language"), ui.segments(new String[]{"Suomi", "English"}, ui.texts.english ? 1 : 0, false,
                new Ui.Pick() {
                    @Override
                    public void pick(int index) {
                        app.store.set("lang", index == 1 ? "en" : "fi");
                        app.rebuild();
                    }
                })));
        parts.add(toggle("buttons"));
        parts.add(toggle("vibration"));
        parts.add(setting(t("theme"), null));
        parts.add(themes());
        parts.add(setting(t("version") + "\u00a0" + app.version(), ui.plain(t("checkUpdates"), new Runnable() {
            @Override
            public void run() {
                checkUpdate();
            }
        })));
        parts.add(stacked(ui.plain(t("resetStats"), new Runnable() {
            @Override
            public void run() {
                ask("resetAsk", "resetWarn", "reset", new Runnable() {
                    @Override
                    public void run() {
                        app.store.resetStats();
                        app.rebuild();
                        close();
                    }
                });
            }
        }), 10));
        parts.add(stacked(ui.plain(t("close"), closer()), 10));
        open(t("settings"), parts.toArray(new View[0]), new Runnable() {
            @Override
            public void run() {
                settings();
            }
        });
    }

    private View toggle(final String key) {
        return setting(t(key), app.ui.segments(new String[]{t("on"), t("off")}, app.store.isOn(key) ? 0 : 1, false,
                new Ui.Pick() {
                    @Override
                    public void pick(int index) {
                        app.store.turn(key, index == 0);
                        app.rebuild();
                    }
                }));
    }

    /** The themes as small pictures, three in a row. */
    private View themes() {
        Ui ui = app.ui;
        LinearLayout all = ui.column();
        LinearLayout row = null;
        int columns = 3;
        for (int i = 0; i < (Theme.ALL.length + columns - 1) / columns * columns; i++) {
            if (i % columns == 0) {
                row = ui.row();
                all.addView(row, Ui.margins(ui.size(Ui.FILL, Ui.WRAP), 0, 0, 0, ui.dp(8)));
            }
            View v = i < Theme.ALL.length ? theme(Theme.ALL[i]) : new View(ui.context);
            row.addView(v, Ui.margins(ui.share(1, i < Theme.ALL.length ? Ui.WRAP : 1), i % columns == 0 ? 0 : ui.dp(8), 0, 0, 0));
        }
        return all;
    }

    private View theme(final Theme theme) {
        Ui ui = app.ui;
        boolean on = theme == ui.theme;
        LinearLayout v = ui.column();
        v.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(8));
        v.setBackground(ui.pressable(ui.outlined(0, on ? ui.theme.mark : ui.theme.line, on ? 3 : 1, 14), 14));
        Blocks.Picture picture = new Blocks.Picture(ui.context, "  3 22 ", " 33322 ");
        picture.setBackground(ui.outlined(theme.table, theme.line, 1, 10));
        FrameLayout frame = new FrameLayout(ui.context);
        frame.addView(picture);
        v.addView(frame, ui.size(Ui.FILL, ui.dp(48)));
        TextView name = ui.text(t(theme.id), 14, ui.theme.text, true);
        name.setGravity(Gravity.CENTER);
        v.addView(name, Ui.margins(ui.size(Ui.FILL, Ui.WRAP), 0, ui.dp(6), 0, 0));
        Ui.asButton(v);
        v.setSelected(on);
        v.setContentDescription(name.getText());
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                app.store.set("theme", theme.id);
                app.rebuild();
            }
        });
        return v;
    }

    /* ---------- Updates: a newer release on GitHub is looked for only when asked in settings ---------- */

    static boolean isNewer(String a, String b) {
        if (!a.matches("\\d{1,8}(\\.\\d{1,8})*") || !b.matches("\\d{1,8}(\\.\\d{1,8})*")) {
            return false;
        }
        String[] x = a.split("\\.");
        String[] y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = (i < x.length ? Integer.parseInt(x[i]) : 0) - (i < y.length ? Integer.parseInt(y[i]) : 0);
            if (d != 0) {
                return d > 0;
            }
        }
        return false;
    }

    /** The button is updateDo, retry or null for none. */
    private void update(final String text, final String action, final Runnable run) {
        TextView words = (TextView) paragraph(text);
        words.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        View close = app.ui.plain(t("close"), closer());
        open(t("update"), new View[]{words, action == null ? bottom(close) : bottom(close, app.ui.primary(t(action), run))},
                new Runnable() {
                    @Override
                    public void run() {
                        boolean wasChecking = checking;
                        update(text, action, run);
                        checking = wasChecking;
                    }
                });
        updateText = words;
    }

    private final Runnable check = new Runnable() {
        @Override
        public void run() {
            checkUpdate();
        }
    };
    private final Runnable install = new Runnable() {
        @Override
        public void run() {
            update(t("loading"), null, null);
            Updater.install(app.getApplicationContext());
        }
    };

    void checkUpdate() {
        update(t("checking"), null, null);
        checking = true;
        Updater.check();
    }

    private void offer() {
        update(app.ui.texts.get("newVersion", latest) + " " + t("updateHow"), "updateDo", install);
    }

    /** States: latest (version), offline, progress (percent), confirm, cancelled, failed. */
    void onUpdate(JSONObject e) {
        String state = e.optString("state");
        boolean answer = state.equals("latest") || state.equals("offline");
        // A check from a window that was closed may answer late: leave the window open now alone.
        if (updateText == null || answer && !checking) {
            return;
        }
        switch (state) {
            case "latest":
                latest = e.optString("version");
                if (isNewer(latest, app.version())) {
                    offer();
                } else {
                    update(app.ui.texts.get("upToDate", app.version()), null, null);
                }
                break;
            case "offline":
                update(t("checkFailed"), "retry", check);
                break;
            case "progress":
                updateText.setText(t("loading") + " " + e.optInt("percent") + " %");
                break;
            case "confirm":
                update(t("confirmInstall"), "retry", install);
                break;
            case "cancelled":
                offer();
                break;
            default:
                update(t("updateFailed"), "retry", install);
        }
    }
}
