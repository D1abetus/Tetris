package fi.tetris.peli;

import android.graphics.Color;

/** The five colour themes, the same as in Pasianssi. */
final class Theme {
    final String id;
    final int table;      // the background
    final int deep;       // the well, the controls and the system bar below them
    final int line;
    final int mist;       // quieter text
    final int text;
    final int glow;       // the main buttons
    final int mark;       // what is chosen
    final int sheet;
    final int button;
    final boolean light;

    static final int INK = 0xFF1B2624;    // text on the main buttons and on paper
    static final int PAPER = 0xFFFFFDF7;

    /** Colours of the pieces I O T S Z J L. Number 0 is not a piece. */
    static final int[] PIECE = {0, 0xFF45B8C4, 0xFFF4BE3C, 0xFFAF6CC4, 0xFF67B35A, 0xFFD9503C, 0xFF5B8DE0, 0xFFEC8A3E};

    private Theme(String id, String table, String deep, String line, String mist, String text,
            String glow, String mark, String sheet, String button) {
        this.id = id;
        this.table = Color.parseColor(table);
        this.deep = Color.parseColor(deep);
        this.line = Color.parseColor(line);
        this.mist = Color.parseColor(mist);
        this.text = Color.parseColor(text);
        this.glow = Color.parseColor(glow);
        this.mark = Color.parseColor(mark);
        this.sheet = Color.parseColor(sheet);
        this.button = Color.parseColor(button);
        this.light = id.equals("light");
    }

    static final Theme[] ALL = {
            new Theme("green", "#123f38", "#0c2f2a", "#3b6a60", "#b9d3ca", "#fffdf7", "#ffc94d", "#ffc94d", "#1a4a42", "#2a6156"),
            new Theme("blue", "#163c62", "#0e2a47", "#41698f", "#bcd3e8", "#fffdf7", "#ffc94d", "#ffc94d", "#1b456f", "#2b5a88"),
            new Theme("wine", "#571f30", "#3c1320", "#8b4d5f", "#e8c8d0", "#fffdf7", "#ffc94d", "#ffc94d", "#652639", "#7d394d"),
            new Theme("night", "#17191d", "#0c0e11", "#4b515c", "#b9bfc9", "#f1f0eb", "#ffc94d", "#ffc94d", "#1f2227", "#30343c"),
            new Theme("light", "#dbe7df", "#c3d5ca", "#8aa496", "#3a5247", "#1b2624", "#f2a31b", "#c2410c", "#f8fbf8", "#dbe7df"),
    };

    static Theme of(String id) {
        for (Theme t : ALL) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return ALL[0];
    }
}
