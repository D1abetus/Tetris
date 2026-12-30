package fi.tetris.peli;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;

/** Goes through the app's windows. With SHOTS set to a folder, also saves a picture of each. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "fi-w393dp-h830dp-xhdpi")
public class AppTest {
    private ActivityController<MainActivity> controller;
    private MainActivity app;

    private void open() {
        ShadowChoreographer.setPaused(false);
        controller = Robolectric.buildActivity(MainActivity.class).setup();
        ShadowLooper.idleMainLooper();
        ShadowChoreographer.setPaused(true); // from here on the game's clock stands still
        app = controller.get();
    }

    private static View find(View v, String text) {
        boolean match = v instanceof TextView && text.contentEquals(((TextView) v).getText())
                || text.contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription());
        if (match && v.hasOnClickListeners()) {
            return v;
        }
        if (v instanceof ViewGroup) {
            // The open window is on top, so it is looked through first.
            for (int i = ((ViewGroup) v).getChildCount() - 1; i >= 0; i--) {
                View f = find(((ViewGroup) v).getChildAt(i), text);
                if (f != null) {
                    return f;
                }
            }
        }
        return null;
    }

    private void tap(String text) {
        View v = find(app.root, text);
        assertNotNull(text, v);
        v.performClick();
        ShadowLooper.idleMainLooper();
    }

    private static boolean shows(View v, String text) {
        if (v instanceof TextView && ((TextView) v).getText().toString().contains(text)) {
            return true;
        }
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                if (shows(((ViewGroup) v).getChildAt(i), text)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void shot(String name) throws Exception {
        ShadowLooper.idleMainLooper();
        String folder = System.getenv("SHOTS");
        int w = app.root.getWidth();
        int h = app.root.getHeight();
        app.root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        app.root.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        app.root.draw(new Canvas(b));
        if (folder != null) {
            try (FileOutputStream out = new FileOutputStream(new File(folder, name + ".png"))) {
                b.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
        }
    }

    /** A game in the middle, so that pictures show something. */
    private static String middle(Engine.Mode mode) {
        String[] rows = {"......3...", ".22..333.5", "622.44.155", "6664411157", "77.4437772", "7.11115222"};
        StringBuilder s = new StringBuilder();
        for (int i = rows.length; i < Engine.HEIGHT; i++) {
            s.append("0000000000");
        }
        for (String r : rows) {
            s.append(r.replace('.', '0'));
        }
        return "1 " + mode.ordinal() + " 1 7 0 1 9 3 0 9 0 0 0 0 83000 12480 27 -1 0 1525643 " + s;
    }

    private void put(Engine.Mode mode) {
        new Store(RuntimeEnvironment.getApplication()).set("game-" + mode, middle(mode));
    }

    @Test
    public void playPauseAndContinue() throws Exception {
        open();
        shot("home");
        tap("Pelaa, Klassinen");
        assertTrue(app.inGame());
        tap("Vasen");
        tap("Käännä");
        tap("Pudota");
        app.onBackPressed();
        assertTrue(app.sheets.isOpen());
        shot("pause");
        tap("Ohjeet");
        shot("rules");
        app.onBackPressed();
        assertTrue(shows(app.root, "Tauko"));
        tap("Koti");
        assertFalse(app.sheets.isOpen());
        assertNotNull(find(app.root, "Jatka, Klassinen"));
        assertEquals(1, app.store.stat(Engine.Mode.MARATHON, "played"));
        controller.pause().stop().destroy();
        open();
        tap("Jatka, Klassinen");
        assertTrue(app.inGame());
        tap("Tauko");
        tap("Uusi peli");
        tap("Aloita uusi");
        assertFalse(app.sheets.isOpen());
        assertEquals(2, app.store.stat(Engine.Mode.MARATHON, "played"));
    }

    @Test
    public void leavingTheAppPausesTheGame() {
        put(Engine.Mode.MARATHON);
        open();
        tap("Jatka, Klassinen");
        controller.pause().stop();
        assertTrue(shows(app.root, "Tauko"));
        controller.start().resume();
        tap("Jatka");
        assertFalse(app.sheets.isOpen());
    }

    @Test
    public void gameOverIsRecorded() throws Exception {
        open();
        tap("Pelaa, Klassinen");
        for (int i = 0; i < 30 && app.inGame(); i++) {
            tap("Pudota");
        }
        assertFalse(app.inGame());
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertTrue(shows(app.root, "Peli päättyi"));
        shot("over");
        assertTrue(app.store.stat(Engine.Mode.MARATHON, "score") > 0);
        assertFalse(app.store.hasGame(Engine.Mode.MARATHON));
        app.onBackPressed();
        assertNotNull(find(app.root, "Pelaa, Klassinen"));
        tap("Tilastot");
        shot("stats");
    }

    @Test
    public void themesAndLanguage() throws Exception {
        put(Engine.Mode.MARATHON);
        open();
        for (Theme t : Theme.ALL) {
            app.store.set("theme", t.id);
            app.rebuild();
            tap("Jatka, Klassinen");
            shot("game-" + t.id);
            app.goHome();
            tap("Asetukset");
            shot("settings-" + t.id);
            tap("Sulje");
        }
        tap("Asetukset");
        tap("English");
        assertTrue(shows(app.root, "Settings"));
        assertEquals("en", app.store.get("lang", ""));
        tap("Close");
        shot("home-light-en");
    }

    @Test
    public void withoutButtons() throws Exception {
        put(Engine.Mode.SPRINT);
        open();
        app.store.turn("buttons", false);
        tap("Jatka, 40 riviä");
        shot("game-gestures");
        assertTrue(find(app.root, "Pudota") == null);
    }

    @Test
    @Config(qualifiers = "w740dp-h360dp-land-xhdpi")
    public void sideways() throws Exception {
        put(Engine.Mode.ULTRA);
        open();
        shot("wide-home");
        tap("Jatka, 2 minuuttia");
        shot("wide-game");
        tap("Tauko");
        shot("wide-pause");
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xhdpi")
    public void smallScreen() throws Exception {
        put(Engine.Mode.MARATHON);
        open();
        shot("small-home");
        tap("Jatka, Klassinen");
        shot("small-game");
        app.onBackPressed();
        tap("Asetukset");
        shot("small-settings");
    }

    @Test
    public void updateWindow() throws Exception {
        open();
        tap("Asetukset");
        // The answers are given here instead of asking GitHub.
        app.sheets.onUpdate(new JSONObject().put("state", "latest").put("version", "9.0"));
        assertTrue("an answer nobody waits for is ignored", shows(app.root, "Asetukset"));
        app.sheets.checkUpdate();
        app.sheets.onUpdate(new JSONObject().put("state", "latest").put("version", app.version()));
        assertTrue(shows(app.root, "Sinulla on uusin versio"));
        app.sheets.checkUpdate();
        app.sheets.onUpdate(new JSONObject().put("state", "offline"));
        assertTrue(shows(app.root, "ei voitu tarkistaa"));
        app.sheets.checkUpdate();
        app.sheets.onUpdate(new JSONObject().put("state", "latest").put("version", "9.0"));
        assertTrue(shows(app.root, "Uusi versio 9.0"));
        shot("update");
        app.sheets.onUpdate(new JSONObject().put("state", "failed"));
        assertTrue(shows(app.root, "ei onnistunut"));
    }

    @Test
    public void versionsAndReleases() throws Exception {
        assertTrue(Sheets.isNewer("1.10", "1.9"));
        assertTrue(Sheets.isNewer("2", "1.9.9"));
        assertFalse(Sheets.isNewer("1.0", "1"));
        assertFalse(Sheets.isNewer("beta", "1.0"));
        String url = Updater.DOWNLOADS + "1.1/Tetris-1.1.apk";
        String json = "{\"tag_name\":\"v1.1\",\"assets\":[{\"browser_download_url\":\"%s\",\"size\":1000}]}";
        Updater.Release r = Updater.parse(String.format(json, url));
        assertEquals("1.1", r.version);
        assertEquals(url, r.url);
        try {
            Updater.parse(String.format(json, "https://example.com/Tetris.apk"));
            fail();
        } catch (JSONException expected) {
            // only this repository's files are accepted
        }
    }

    /** Moves a finger over the board in ten steps, in the given time. */
    private static void finger(View v, float x, float y, float toX, float toY, int ms) {
        long at = 1000;
        for (int i = 0; i <= 11; i++) {
            int action = i == 0 ? MotionEvent.ACTION_DOWN : i == 11 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_MOVE;
            float part = Math.min(i, 10) / 10f;
            MotionEvent e = MotionEvent.obtain(at, at + (long) (ms * part), action, x + (toX - x) * part, y + (toY - y) * part, 0);
            v.onTouchEvent(e);
            e.recycle();
        }
    }

    @Test
    public void gesturesOnTheBoard() {
        open();
        final int[] n = new int[5]; // columns moved, steps, turns, drops, holds
        BoardView v = new BoardView(app.ui, new Engine(Engine.Mode.MARATHON, 1, new java.util.Random(1)), new BoardView.Player() {
            @Override
            public void move(int dx) {
                n[0] += dx;
            }

            @Override
            public void step() {
                n[1]++;
            }

            @Override
            public void rotate() {
                n[2]++;
            }

            @Override
            public void drop() {
                n[3]++;
            }

            @Override
            public void hold() {
                n[4]++;
            }
        });
        v.layout(0, 0, 786, 1300);
        finger(v, 300, 600, 300, 600, 50);
        assertArrayEquals(new int[]{0, 0, 1, 0, 0}, n);
        finger(v, 300, 600, 480, 610, 300);
        assertTrue(n[0] >= 2 && n[0] <= 4);
        finger(v, 480, 600, 300, 610, 300);
        assertArrayEquals(new int[]{0, 0, 1, 0, 0}, n);
        finger(v, 300, 400, 305, 700, 1500);
        assertTrue(n[1] >= 4 && n[3] == 0);
        finger(v, 300, 400, 305, 800, 100);
        assertEquals(1, n[3]);
        finger(v, 300, 800, 305, 500, 150);
        assertEquals("a swipe up turns", 2, n[2]);
        finger(v, 740, 100, 740, 100, 50);
        assertEquals("a tap on the held piece", 1, n[4]);
        assertEquals(0, n[0]);
        finger(v, 300, 600, 330, 602, 60);
        assertEquals("a short swipe moves one column", 1, n[0]);
        finger(v, 330, 600, 300, 602, 60);
        assertEquals(0, n[0]);
        assertEquals(2, n[2]);
        assertEquals(1, n[3]);
    }
}
