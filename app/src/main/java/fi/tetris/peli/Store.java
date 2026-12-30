package fi.tetris.peli;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Random;

/** Settings, records and unfinished games, kept on the phone. */
final class Store {
    private static final String[] STATS = {"played", "score", "lines", "level", "time"};
    private final SharedPreferences prefs;

    Store(Context context) {
        prefs = context.getSharedPreferences("tetris", Context.MODE_PRIVATE);
    }

    String get(String key, String otherwise) {
        return prefs.getString(key, otherwise);
    }

    void set(String key, String value) {
        prefs.edit().putString(key, value).apply();
    }

    boolean isOn(String key) {
        return prefs.getBoolean(key, true);
    }

    void turn(String key, boolean on) {
        prefs.edit().putBoolean(key, on).apply();
    }

    Theme theme() {
        return Theme.of(get("theme", "green"));
    }

    int startLevel() {
        return prefs.getInt("startLevel", 1);
    }

    void setStartLevel(int level) {
        prefs.edit().putInt("startLevel", level).apply();
    }

    /* ---------- Unfinished games, one for each mode ---------- */

    boolean hasGame(Engine.Mode mode) {
        return loadGame(mode) != null;
    }

    Engine loadGame(Engine.Mode mode) {
        String saved = prefs.getString("game-" + mode, null);
        Engine e = saved == null ? null : Engine.load(saved, new Random());
        return e != null && e.mode == mode ? e : null;
    }

    void saveGame(Engine game) {
        if (game.end() == Engine.End.NONE) {
            set("game-" + game.mode, game.save());
        } else {
            prefs.edit().remove("game-" + game.mode).apply();
        }
    }

    /* ---------- Records ---------- */

    /** played, score, lines, level or time (milliseconds). 0 when there is none yet. */
    long stat(Engine.Mode mode, String name) {
        return prefs.getLong("stat-" + mode + "-" + name, 0);
    }

    private void setStat(Engine.Mode mode, String name, long value) {
        prefs.edit().putLong("stat-" + mode + "-" + name, value).apply();
    }

    void countGame(Engine.Mode mode) {
        setStat(mode, "played", stat(mode, "played") + 1);
    }

    private boolean raise(Engine.Mode mode, String name, long value) {
        long old = stat(mode, name);
        if (value > old) {
            setStat(mode, name, value);
        }
        return old > 0 && value > old;
    }

    /** Records a finished game. Returns true when it beat an earlier best result. */
    boolean finish(Engine game) {
        raise(game.mode, "lines", game.lines());
        raise(game.mode, "level", game.level());
        boolean best = raise(game.mode, "score", game.score());
        if (game.mode != Engine.Mode.SPRINT) {
            return best;
        }
        long old = stat(game.mode, "time");
        if (game.end() != Engine.End.FINISHED || old > 0 && old <= game.elapsed()) {
            return false;
        }
        setStat(game.mode, "time", game.elapsed());
        return old > 0;
    }

    void resetStats() {
        SharedPreferences.Editor e = prefs.edit();
        for (Engine.Mode m : Engine.Mode.values()) {
            for (String name : STATS) {
                e.remove("stat-" + m + "-" + name);
            }
        }
        e.apply();
    }
}
