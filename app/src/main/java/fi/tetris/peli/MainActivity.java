package fi.tetris.peli;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;

import org.json.JSONObject;

import java.util.Random;

/** Switches between the home page and a game, and follows the life of the app. */
public class MainActivity extends Activity {
    FrameLayout root;
    Store store;
    Ui ui;
    Sheets sheets;
    private View page;
    private GameScreen game;   // null on the home page
    private boolean visible;

    private final Updater.Listener updates = new Updater.Listener() {
        @Override
        public void onUpdate(final JSONObject event) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (!isDestroyed()) {
                        sheets.onUpdate(event);
                    }
                }
            });
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        sheets = new Sheets(this);
        root = new FrameLayout(this);
        if (Build.VERSION.SDK_INT >= 35) {
            // Android 15 and later draw apps edge to edge: keep clear of the bars and the camera.
            root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    if (i.left != v.getPaddingLeft() || i.top != v.getPaddingTop()
                            || i.right != v.getPaddingRight() || i.bottom != v.getPaddingBottom()) {
                        v.setPadding(i.left, i.top, i.right, i.bottom);
                        v.post(new Runnable() {
                            @Override
                            public void run() {
                                rebuild(); // widths are worked out from the space that is left
                            }
                        });
                    }
                    return WindowInsets.CONSUMED;
                }
            });
        }
        setContentView(root);
        Updater.listener = updates;
        rebuild();
    }

    /* ---------- Pages ---------- */

    /** The width that is left between the system bars. */
    int width() {
        int all = root.getWidth() > 0 ? root.getWidth() : ui.dp(getResources().getConfiguration().screenWidthDp);
        return all - root.getPaddingLeft() - root.getPaddingRight();
    }

    /** Draws the page and the open window again, in the chosen theme and language. */
    void rebuild() {
        if (isDestroyed()) {
            return;
        }
        ui = new Ui(this, store.theme(), new Texts(store.get("lang", "fi")));
        setTitle(ui.t("title"));
        paintBars();
        Configuration c = getResources().getConfiguration();
        boolean wide = c.screenWidthDp > c.screenHeightDp && c.screenHeightDp <= 500;
        if (game != null) {
            boolean running = game.isRunning();
            if (running) {
                game.stop();
            }
            Engine engine = game.game;
            game = new GameScreen(this, engine);
            show(game.build(wide));
            if (running) {
                game.start();
            }
        } else {
            show(HomeScreen.build(this, wide));
        }
        sheets.rebuild();
    }

    private void show(View next) {
        if (page != null) {
            root.removeView(page);
        }
        page = next;
        root.addView(page, 0, new FrameLayout.LayoutParams(Ui.FILL, Ui.FILL));
        coverPage(sheets.isOpen());
    }

    /** Hides the page from screen readers while a window is open over it. */
    void coverPage(boolean covered) {
        page.setImportantForAccessibility(covered ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    @SuppressWarnings("deprecation") // the older calls are for Android 14 and earlier
    private void paintBars() {
        Theme t = ui.theme;
        root.setBackgroundColor(t.table);
        getWindow().setStatusBarColor(t.table);
        getWindow().setNavigationBarColor(t.deep);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController bars = getWindow().getInsetsController();
            int dark = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (bars != null) {
                bars.setSystemBarsAppearance(t.light ? dark : 0, dark);
            }
        } else {
            root.setSystemUiVisibility(t.light
                    ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        }
    }

    String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    /* ---------- The game ---------- */

    /** True while a game is open and not over. */
    boolean inGame() {
        return game != null && game.game.end() == Engine.End.NONE;
    }

    void openGame(Engine.Mode mode) {
        Engine saved = store.loadGame(mode);
        if (saved == null) {
            newGame(mode);
        } else {
            play(saved);
        }
    }

    void newGame() {
        newGame(game.game.mode);
    }

    private void newGame(Engine.Mode mode) {
        store.countGame(mode);
        Engine e = new Engine(mode, store.startLevel(), new Random());
        store.saveGame(e);
        play(e);
    }

    private void play(Engine engine) {
        if (game != null) {
            game.stop();
        }
        game = new GameScreen(this, engine);
        rebuild();
        resumeGame();
    }

    void resumeGame() {
        if (visible && inGame()) {
            game.start();
        } else if (inGame()) {
            sheets.pause();
        }
    }

    void pauseGame() {
        if (!inGame()) {
            return;
        }
        game.stop();
        store.saveGame(game.game);
        if (!sheets.isOpen()) {
            sheets.pause();
        }
    }

    void gameEnded() {
        final GameScreen ended = game;
        store.saveGame(ended.game);
        final boolean record = store.finish(ended.game);
        root.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (game != null && game.game == ended.game && !isDestroyed()) {
                    sheets.ended(ended.game, record);
                }
            }
        }, 700);
    }

    void goHome() {
        if (game != null) {
            game.stop();
            store.saveGame(game.game);
        }
        game = null;
        sheets.dismiss();
        rebuild();
    }

    /* ---------- Android ---------- */

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
    }

    @Override
    protected void onPause() {
        visible = false;
        pauseGame();
        super.onPause();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        pauseGame();
        rebuild();
        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b, int oldL, int oldT, int oldR, int oldB) {
                root.removeOnLayoutChangeListener(this);
                root.post(new Runnable() {
                    @Override
                    public void run() {
                        rebuild(); // now that the new width is known
                    }
                });
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (game != null) {
            game.stop();
        }
        if (Updater.listener == updates) {
            Updater.listener = null;
        }
        super.onDestroy();
    }

    @SuppressWarnings("deprecation") // the manifest keeps the older back button in use
    @Override
    public void onBackPressed() {
        if (sheets.isOpen()) {
            sheets.back();
        } else if (inGame()) {
            pauseGame();
        } else if (game != null) {
            goHome();
        } else {
            moveTaskToBack(true);
        }
    }
}
