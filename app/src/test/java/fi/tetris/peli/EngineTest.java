package fi.tetris.peli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class EngineTest {
    private static final int I = 1;
    private static final int O = 2;
    private static final int T = 3;

    private static Engine game(Engine.Mode mode, int level) {
        return new Engine(mode, level, new Random(1));
    }

    /** A classic game with a chosen falling piece over the given bottom rows ('#' is filled). */
    private static Engine with(int piece, String... rows) {
        return with(Engine.Mode.MARATHON, 0, false, piece, rows);
    }

    private static Engine with(Engine.Mode mode, int lines, boolean backToBack, int piece, String... rows) {
        StringBuilder board = new StringBuilder();
        for (int i = 0; i < Engine.HEIGHT - rows.length; i++) {
            board.append("0000000000");
        }
        for (String r : rows) {
            assertEquals(Engine.WIDTH, r.length());
            board.append(r.replace('.', '0').replace('#', '7'));
        }
        int x = piece == O ? 4 : 3;
        Engine e = Engine.load("1 " + mode.ordinal() + " 1 " + piece + " 0 " + x + " 3 0 0 3 0 0 0 0 0 0 " + lines + " -1 "
                + (backToBack ? 1 : 0) + " 1234567 " + board, new Random(1));
        assertNotNull(e);
        return e;
    }

    private static void run(Engine e, int ms) {
        for (int i = 0; i < ms; i += 10) {
            e.tick(10);
        }
    }

    @Test
    public void everySetOfSevenHasEachPieceOnce() {
        Engine e = game(Engine.Mode.MARATHON, 1);
        for (int set = 0; set < 3; set++) {
            Set<Integer> seen = new HashSet<>();
            for (int i = 0; i < 7; i++) {
                seen.add(e.piece());
                // Spread the pieces so that the game does not end.
                int way = i % 3 - 1;
                for (int k = 0; k < 5; k++) {
                    e.move(way);
                }
                assertTrue(e.drop());
                run(e, Engine.CLEAR_MS + 10);
            }
            assertEquals(7, seen.size());
        }
    }

    @Test
    public void piecesStopAtTheWalls() {
        Engine e = with(O);
        int steps = 0;
        while (e.move(-1)) {
            steps++;
        }
        assertEquals(4, steps);
        steps = 0;
        while (e.move(1)) {
            steps++;
        }
        assertEquals(8, steps);
    }

    @Test
    public void fallsByItselfAndLocksOnTheGround() {
        Engine e = with(O);
        run(e, 1010);
        assertEquals(4, e.y());
        int count = e.pieceCount();
        run(e, 25_000);
        assertTrue(e.pieceCount() > count);
        assertEquals(O, e.at(Engine.HEIGHT - 1, 4));
        assertEquals(O, e.at(Engine.HEIGHT - 2, 5));
        assertEquals(0, e.score());
    }

    @Test
    public void fourRowsAtOnce() {
        String row = "#########.";
        Engine e = with(I, row, row, row, row);
        assertTrue(e.rotate(true));
        while (e.move(1)) {
            // to the right wall
        }
        int fall = e.landingRow() - e.y();
        assertTrue(e.drop());
        assertEquals(4, e.lines());
        assertEquals(800 + 2L * fall, e.score());
        assertTrue(e.clearing());
        assertEquals(0, e.piece());
        run(e, Engine.CLEAR_MS + 10);
        assertFalse(e.clearing());
        assertTrue(e.piece() != 0);
        for (int x = 0; x < Engine.WIDTH; x++) {
            assertEquals(0, e.at(Engine.HEIGHT - 1, x));
        }
    }

    @Test
    public void secondTetrisInARowScoresHalfAsMuchMore() {
        String row = "#########.";
        Engine e = with(Engine.Mode.MARATHON, 4, true, I, row, row, row, row);
        e.rotate(true);
        while (e.move(1)) {
            // to the right wall
        }
        e.drop();
        assertEquals(1200, e.lastGain());
    }

    @Test
    public void rowsAboveMoveDown() {
        Engine e = with(I, "#.........", "###....###");
        assertTrue(e.drop());
        assertEquals(1, e.lines());
        run(e, Engine.CLEAR_MS + 10);
        assertEquals(7, e.at(Engine.HEIGHT - 1, 0));
        assertEquals(0, e.at(Engine.HEIGHT - 1, 1));
        assertEquals(0, e.at(Engine.HEIGHT - 2, 0));
    }

    @Test
    public void levelRisesEveryTenRows() {
        Engine e = with(Engine.Mode.MARATHON, 9, false, I, "###....###");
        assertEquals(1, e.level());
        e.drop();
        assertEquals(2, e.level());
        assertTrue(Engine.rowMs(2) < Engine.rowMs(1));
        assertEquals(1000, Engine.rowMs(1), 0.001);
        assertEquals(Engine.rowMs(20), Engine.rowMs(35), 0);
    }

    @Test
    public void turningFourTimesComesBack() {
        for (int p = 1; p <= Engine.PIECES; p++) {
            for (boolean way : new boolean[]{true, false}) {
                Engine e = with(p);
                run(e, 3000);
                int x = e.x();
                int y = e.y();
                for (int i = 0; i < 4; i++) {
                    assertTrue(e.rotate(way));
                }
                assertEquals(0, e.turns());
                assertEquals(x, e.x());
                assertEquals(y, e.y());
            }
        }
    }

    @Test
    public void turningAtTheWallKicksThePieceAway() {
        for (int p : new int[]{I, T}) {
            Engine e = with(p);
            run(e, 3000);
            e.rotate(true);
            while (e.move(-1)) {
                // to the left wall
            }
            assertTrue(e.x() < 0);
            assertTrue(e.rotate(true));
            assertEquals(0, e.x());
        }
    }

    @Test
    public void holdWorksOncePerPiece() {
        Engine e = with(T);
        assertTrue(e.swap());
        assertEquals(T, e.hold());
        assertEquals(1, e.piece());
        assertFalse(e.swap());
        e.drop();
        assertTrue(e.swap());
        assertEquals(T, e.piece());
        assertEquals(2, e.hold());
    }

    @Test
    public void movingOnTheGroundDoesNotLastForever() {
        Engine e = with(O);
        while (e.step()) {
            // to the ground
        }
        int count = e.pieceCount();
        int ms = 0;
        while (e.pieceCount() == count) {
            e.tick(100);
            e.move(ms / 100 % 2 == 0 ? 1 : -1);
            ms += 100;
            assertTrue("still not locked", ms < 10_000);
        }
        assertTrue("locked too early", ms > 1000);
    }

    @Test
    public void gameEndsWhenPiecesPileUp() {
        Engine e = game(Engine.Mode.MARATHON, 1);
        for (int i = 0; i < 30 && e.end() == Engine.End.NONE; i++) {
            e.drop();
        }
        assertEquals(Engine.End.TOPPED_OUT, e.end());
        assertFalse(e.move(1));
        assertFalse(e.drop());
    }

    @Test
    public void sprintEndsAtFortyRows() {
        Engine e = with(Engine.Mode.SPRINT, 39, false, I, "#.........", "###....###");
        e.drop();
        assertEquals(Engine.End.FINISHED, e.end());
        assertEquals(40, e.lines());
        long time = e.elapsed();
        e.tick(100);
        assertEquals(time, e.elapsed());
    }

    @Test
    public void ultraEndsAfterTwoMinutes() {
        Engine e = with(Engine.Mode.ULTRA, 0, false, O);
        for (int i = 0; i < 1200 && e.end() == Engine.End.NONE; i++) {
            e.tick(100);
            if (i % 40 == 0) {
                e.swap();
                for (int k = 0; k < 4; k++) {
                    e.move(i / 40 % 3 - 1);
                }
            }
        }
        if (e.end() == Engine.End.FINISHED) {
            assertEquals(Engine.ULTRA_MS, e.elapsed());
        }
        e = Engine.load(with(Engine.Mode.ULTRA, 0, false, O).save().replaceFirst("^((\\S+ ){14})\\S+", "$1119990"), new Random(1));
        assertNotNull(e);
        e.tick(20);
        assertEquals(Engine.End.FINISHED, e.end());
        assertEquals(Engine.ULTRA_MS, e.elapsed());
    }

    @Test
    public void savedGameGoesOnTheSame() {
        Engine a = game(Engine.Mode.MARATHON, 5);
        Random moves = new Random(7);
        for (int i = 0; i < 4000 && a.end() == Engine.End.NONE; i++) {
            act(a, moves.nextInt(12));
            if (a.end() == Engine.End.NONE) {
                Engine b = Engine.load(a.save(), new Random(1));
                assertNotNull(a.save(), b);
                assertEquals(a.save(), b.save());
            }
        }
    }

    @Test
    public void randomPlayKeepsTheRules() {
        for (int seed = 0; seed < 200; seed++) {
            Random r = new Random(seed);
            Engine e = new Engine(Engine.Mode.values()[seed % 3], 1 + seed % 20, r);
            for (int i = 0; i < 20_000 && e.end() == Engine.End.NONE; i++) {
                int before = e.pieceCount();
                act(e, r.nextInt(12));
                assertTrue(e.pieceCount() - before <= 1);
                if (e.piece() != 0) {
                    assertTrue(e.landingRow() >= e.y());
                    int[] c = Engine.cells(e.piece(), e.turns());
                    for (int k = 0; k < 8; k += 2) {
                        assertEquals(0, e.at(e.y() + c[k + 1], e.x() + c[k]));
                    }
                }
                if (!e.clearing()) {
                    for (int row = 0; row < Engine.HEIGHT; row++) {
                        assertFalse(e.isFull(row));
                    }
                }
            }
            assertTrue(e.end() != Engine.End.NONE);
        }
    }

    private static void act(Engine e, int what) {
        switch (what) {
            case 0: e.move(-1); break;
            case 1: e.move(1); break;
            case 2: e.rotate(true); break;
            case 3: e.rotate(false); break;
            case 4: e.step(); break;
            case 5: e.drop(); break;
            case 6: e.swap(); break;
            case 7: e.soft = !e.soft; break;
            default: e.tick(16);
        }
    }

    @Test
    public void brokenSaveIsRefused() {
        String good = game(Engine.Mode.MARATHON, 1).save();
        assertNotNull(Engine.load(good, new Random()));
        assertNull(Engine.load("", new Random()));
        assertNull(Engine.load(good.substring(0, good.length() - 1), new Random()));
        assertNull(Engine.load(good.replaceFirst("^1 0", "1 9"), new Random()));
        assertNull(Engine.load(good.replaceFirst("^(\\S+ \\S+ \\S+) \\S+", "$1 8"), new Random()));
    }
}
