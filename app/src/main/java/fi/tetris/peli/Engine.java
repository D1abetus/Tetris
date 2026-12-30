package fi.tetris.peli;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The rules of the game, with no user interface. Time comes in through tick(), so a game
 * can be saved, restored and tested without a clock.
 *
 * Rows are counted from the top. The first HIDDEN rows are above the visible board.
 */
final class Engine {
    static final int WIDTH = 10;
    static final int VISIBLE = 20;
    static final int HIDDEN = 4;
    static final int HEIGHT = VISIBLE + HIDDEN;
    static final int NEXT = 3;

    static final int SPRINT_LINES = 40;
    static final long ULTRA_MS = 120_000;
    static final int CLEAR_MS = 260;

    private static final int LOCK_MS = 500;
    private static final int MAX_LOCK_RESETS = 15;
    private static final int SOFT_MS = 40;
    private static final int TOP_SPEED_LEVEL = 20;

    enum Mode { MARATHON, SPRINT, ULTRA }

    enum End { NONE, TOPPED_OUT, FINISHED }

    /** Pieces are numbered 1-7 (I O T S Z J L), because 0 is an empty square on the board. */
    static final int PIECES = 7;
    private static final int[] BOX = {0, 4, 2, 3, 3, 3, 3, 3};
    private static final int[][] SPAWN = {
            {},
            {0, 1, 1, 1, 2, 1, 3, 1},
            {0, 0, 1, 0, 0, 1, 1, 1},
            {1, 0, 0, 1, 1, 1, 2, 1},
            {1, 0, 2, 0, 0, 1, 1, 1},
            {0, 0, 1, 0, 1, 1, 2, 1},
            {0, 0, 0, 1, 1, 1, 2, 1},
            {2, 0, 0, 1, 1, 1, 2, 1},
    };
    /** CELLS[piece][turns] holds four x, y pairs inside the piece's box. */
    private static final int[][][] CELLS = new int[PIECES + 1][4][];

    static {
        for (int p = 1; p <= PIECES; p++) {
            CELLS[p][0] = SPAWN[p];
            for (int r = 1; r < 4; r++) {
                int[] from = CELLS[p][r - 1];
                int[] to = new int[8];
                for (int i = 0; i < 8; i += 2) {
                    to[i] = BOX[p] - 1 - from[i + 1];
                    to[i + 1] = from[i];
                }
                CELLS[p][r] = to;
            }
        }
    }

    /**
     * Standard (SRS) wall kicks for a clockwise turn from each position, x right and y up.
     * A counterclockwise turn uses the opposite of the clockwise turn it undoes.
     */
    private static final int[][] KICKS = {
            {0, 0, -1, 0, -1, 1, 0, -2, -1, -2},
            {0, 0, 1, 0, 1, -1, 0, 2, 1, 2},
            {0, 0, 1, 0, 1, 1, 0, -2, 1, -2},
            {0, 0, -1, 0, -1, -1, 0, 2, -1, 2},
    };
    private static final int[][] KICKS_I = {
            {0, 0, -2, 0, 1, 0, -2, -1, 1, 2},
            {0, 0, -1, 0, 2, 0, -1, 2, 2, -1},
            {0, 0, 2, 0, -1, 0, 2, 1, -1, -2},
            {0, 0, 1, 0, -2, 0, 1, -2, -2, 1},
    };
    private static final int[] LINE_SCORE = {0, 100, 300, 500, 800};

    final Mode mode;
    final int startLevel;
    private final Random random;
    private final int[][] board = new int[HEIGHT][WIDTH];
    private final ArrayDeque<Integer> queue = new ArrayDeque<>();

    private int piece;
    private int turns;
    private int x;
    private int y;
    private int hold;
    private boolean holdUsed;
    private int lowest;      // lowest row the piece has reached
    private int lockResets;
    private double fallMs;
    private double lockMs;
    private double clearMs;  // time left of the clearing animation, 0 when none
    private double elapsed;

    private long score;
    private int lines;
    private int combo = -1;  // clears in a row, -1 when the last piece cleared nothing
    private boolean backToBack;
    private End end = End.NONE;

    /** Set while the player holds the piece down. Not saved. */
    boolean soft;

    // What the last locked piece did, for the user interface. Not saved.
    private int pieceCount;
    private int lastLines;
    private long lastGain;

    Engine(Mode mode, int startLevel, Random random) {
        this(mode, startLevel, random, true);
    }

    private Engine(Mode mode, int startLevel, Random random, boolean deal) {
        this.mode = mode;
        this.startLevel = mode == Mode.MARATHON ? startLevel : 1;
        this.random = random;
        if (deal) {
            spawn(draw());
        }
    }

    /* ---------- What the game looks like ---------- */

    static int[] cells(int piece, int turns) {
        return CELLS[piece][turns];
    }

    int at(int row, int column) {
        return board[row][column];
    }

    /** The falling piece, or 0 while rows are being cleared. */
    int piece() {
        return piece;
    }

    int turns() {
        return turns;
    }

    int x() {
        return x;
    }

    int y() {
        return y;
    }

    int hold() {
        return hold;
    }

    boolean canHold() {
        return !holdUsed;
    }

    int[] next() {
        int[] n = new int[NEXT];
        int i = 0;
        for (int p : queue) {
            if (i == NEXT) {
                break;
            }
            n[i++] = p;
        }
        return n;
    }

    long score() {
        return score;
    }

    int lines() {
        return lines;
    }

    int level() {
        return mode == Mode.MARATHON ? startLevel + lines / 10 : 1;
    }

    long elapsed() {
        return (long) elapsed;
    }

    End end() {
        return end;
    }

    /** Goes up with every new piece. */
    int pieceCount() {
        return pieceCount;
    }

    int lastLines() {
        return lastLines;
    }

    long lastGain() {
        return lastGain;
    }

    boolean clearing() {
        return clearMs > 0;
    }

    /** From 0 to 1 while full rows are fading away. */
    float clearProgress() {
        return (float) (1 - clearMs / CLEAR_MS);
    }

    boolean isFull(int row) {
        for (int c : board[row]) {
            if (c == 0) {
                return false;
            }
        }
        return true;
    }

    /** The row where the piece would land. */
    int landingRow() {
        int to = y;
        while (fits(piece, turns, x, to + 1)) {
            to++;
        }
        return to;
    }

    /* ---------- Moves ---------- */

    private boolean canPlay() {
        return end == End.NONE && piece != 0;
    }

    private boolean fits(int p, int r, int px, int py) {
        int[] c = CELLS[p][r];
        for (int i = 0; i < 8; i += 2) {
            int cx = px + c[i];
            int cy = py + c[i + 1];
            if (cx < 0 || cx >= WIDTH || cy < 0 || cy >= HEIGHT || board[cy][cx] != 0) {
                return false;
            }
        }
        return true;
    }

    /** Moves one column: -1 is left and 1 is right. */
    boolean move(int dx) {
        if (!canPlay() || !fits(piece, turns, x + dx, y)) {
            return false;
        }
        x += dx;
        moved();
        return true;
    }

    boolean rotate(boolean clockwise) {
        if (!canPlay()) {
            return false;
        }
        if (BOX[piece] == 2) {
            return true; // the square looks the same every way up
        }
        int to = (turns + (clockwise ? 1 : 3)) % 4;
        int[] kicks = (BOX[piece] == 4 ? KICKS_I : KICKS)[clockwise ? turns : to];
        int sign = clockwise ? 1 : -1;
        for (int i = 0; i < kicks.length; i += 2) {
            int nx = x + sign * kicks[i];
            int ny = y - sign * kicks[i + 1];
            if (fits(piece, to, nx, ny)) {
                turns = to;
                x = nx;
                y = ny;
                moved();
                return true;
            }
        }
        return false;
    }

    /** A piece on the ground gets more time when it is moved, but not endlessly. */
    private void moved() {
        if (y > lowest) {
            lowest = y;
            lockResets = 0;
            lockMs = 0;
        } else if (lockMs > 0 && lockResets < MAX_LOCK_RESETS) {
            lockResets++;
            lockMs = 0;
        }
    }

    private boolean fall() {
        if (!fits(piece, turns, x, y + 1)) {
            return false;
        }
        y++;
        if (y > lowest) {
            lowest = y;
            lockResets = 0;
            lockMs = 0;
        }
        return true;
    }

    /** One row down by hand. */
    boolean step() {
        if (!canPlay() || !fall()) {
            return false;
        }
        score++;
        fallMs = 0;
        return true;
    }

    boolean drop() {
        if (!canPlay()) {
            return false;
        }
        int to = landingRow();
        score += 2L * (to - y);
        y = to;
        lock();
        return true;
    }

    /** Puts the piece aside and takes the one there, once for each piece. */
    boolean swap() {
        if (!canPlay() || holdUsed) {
            return false;
        }
        int back = hold;
        hold = piece;
        spawn(back == 0 ? draw() : back);
        holdUsed = true;
        return true;
    }

    /* ---------- Time ---------- */

    static double rowMs(int level) {
        int l = Math.min(level, TOP_SPEED_LEVEL) - 1;
        return 1000 * Math.pow(0.8 - l * 0.007, l);
    }

    void tick(double ms) {
        if (end != End.NONE) {
            return;
        }
        elapsed += ms;
        if (mode == Mode.ULTRA && elapsed >= ULTRA_MS) {
            elapsed = ULTRA_MS;
            finishClearing();
            end = End.FINISHED;
            return;
        }
        if (clearMs > 0) {
            clearMs -= ms;
            if (clearMs <= 0) {
                finishClearing();
                spawn(draw());
            }
            return;
        }
        double row = rowMs(level());
        if (soft) {
            row = Math.min(row, SOFT_MS);
        }
        fallMs += ms;
        while (fallMs >= row && fall()) {
            fallMs -= row;
            if (soft) {
                score++;
            }
        }
        if (fits(piece, turns, x, y + 1)) {
            return;
        }
        fallMs = 0;
        lockMs += ms;
        if (lockMs >= LOCK_MS) {
            lock();
        }
    }

    private void lock() {
        int[] c = CELLS[piece][turns];
        boolean seen = false;
        for (int i = 0; i < 8; i += 2) {
            int row = y + c[i + 1];
            board[row][x + c[i]] = piece;
            seen |= row >= HIDDEN;
        }
        piece = 0;
        int full = 0;
        for (int row = 0; row < HEIGHT; row++) {
            if (isFull(row)) {
                full++;
            }
        }
        long gain = 0;
        if (full > 0) {
            combo++;
            gain = LINE_SCORE[full];
            if (full == 4) {
                if (backToBack) {
                    gain += gain / 2;
                }
                backToBack = true;
            } else {
                backToBack = false;
            }
            gain = (gain + 50L * combo) * level();
            score += gain;
            lines += full;
            clearMs = CLEAR_MS;
        } else {
            combo = -1;
        }
        lastLines = full;
        lastGain = gain;
        if (mode == Mode.SPRINT && lines >= SPRINT_LINES) {
            finishClearing();
            end = End.FINISHED;
        } else if (full == 0) {
            if (seen) {
                spawn(draw());
            } else {
                end = End.TOPPED_OUT; // the whole piece stayed above the board
            }
        }
    }

    private void finishClearing() {
        clearMs = 0;
        int to = HEIGHT - 1;
        for (int from = HEIGHT - 1; from >= 0; from--) {
            if (!isFull(from)) {
                if (to != from) {
                    System.arraycopy(board[from], 0, board[to], 0, WIDTH);
                }
                to--;
            }
        }
        for (; to >= 0; to--) {
            Arrays.fill(board[to], 0);
        }
    }

    /* ---------- New pieces ---------- */

    /** Pieces come in shuffled sets of seven, so none stays away for long. */
    private int draw() {
        while (queue.size() <= NEXT) {
            List<Integer> bag = new ArrayList<>();
            for (int p = 1; p <= PIECES; p++) {
                bag.add(p);
            }
            Collections.shuffle(bag, random);
            queue.addAll(bag);
        }
        return queue.remove();
    }

    private void spawn(int p) {
        piece = p;
        turns = 0;
        x = BOX[p] == 2 ? 4 : 3;
        y = HIDDEN - 2;
        lowest = y;
        lockResets = 0;
        lockMs = 0;
        fallMs = 0;
        holdUsed = false;
        pieceCount++;
        if (fits(p, 0, x, y)) {
            fall(); // show the piece at once
        } else {
            piece = 0;
            end = End.TOPPED_OUT;
        }
    }

    /* ---------- Saving ---------- */

    /** The unfinished game as text. */
    String save() {
        StringBuilder s = new StringBuilder("1");
        long[] numbers = {mode.ordinal(), startLevel, piece, turns, x, y, hold, holdUsed ? 1 : 0, lowest,
                lockResets, (long) fallMs, (long) lockMs, (long) Math.ceil(clearMs), (long) elapsed,
                score, lines, combo, backToBack ? 1 : 0};
        for (long n : numbers) {
            s.append(' ').append(n);
        }
        s.append(' ');
        for (int p : queue) {
            s.append(p);
        }
        s.append(' ');
        for (int[] row : board) {
            for (int c : row) {
                s.append(c);
            }
        }
        return s.toString();
    }

    /** Returns null when the text is not a saved game that can go on. */
    static Engine load(String saved, Random random) {
        String[] f = saved.split(" ");
        if (f.length != 21 || !f[0].equals("1") || f[20].length() != WIDTH * HEIGHT || !f[19].matches("[1-7]+")
                || !f[20].matches("[0-7]+")) {
            return null;
        }
        try {
            Engine e = new Engine(Mode.values()[Integer.parseInt(f[1])], Integer.parseInt(f[2]), random, false);
            e.piece = Integer.parseInt(f[3]);
            e.turns = Integer.parseInt(f[4]);
            e.x = Integer.parseInt(f[5]);
            e.y = Integer.parseInt(f[6]);
            e.hold = Integer.parseInt(f[7]);
            e.holdUsed = f[8].equals("1");
            e.lowest = Integer.parseInt(f[9]);
            e.lockResets = Integer.parseInt(f[10]);
            e.fallMs = Long.parseLong(f[11]);
            e.lockMs = Long.parseLong(f[12]);
            e.clearMs = Long.parseLong(f[13]);
            e.elapsed = Long.parseLong(f[14]);
            e.score = Long.parseLong(f[15]);
            e.lines = Integer.parseInt(f[16]);
            e.combo = Integer.parseInt(f[17]);
            e.backToBack = f[18].equals("1");
            for (char c : f[19].toCharArray()) {
                e.queue.add(c - '0');
            }
            for (int i = 0; i < f[20].length(); i++) {
                e.board[i / WIDTH][i % WIDTH] = f[20].charAt(i) - '0';
            }
            boolean falling = e.piece != 0 && e.clearMs == 0 && e.fits(e.piece, e.turns, e.x, e.y);
            boolean clearing = e.piece == 0 && e.clearMs > 0;
            boolean sane = e.startLevel >= 1 && e.hold >= 0 && e.hold <= PIECES && e.queue.size() >= NEXT;
            return sane && (falling || clearing) ? e : null;
        } catch (RuntimeException broken) {
            return null;
        }
    }
}
