package fi.tetris.peli;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;

/** Draws the board, the pieces beside it and the score, and turns finger movements into moves. */
@SuppressLint("ViewConstructor")
final class BoardView extends View {
    interface Player {
        void move(int dx);

        void step();

        void rotate();

        void drop();

        void hold();
    }

    private static final long MESSAGE_MS = 1100;

    private final Ui ui;
    private final Engine game;
    private final Player player;
    private final Blocks blocks = new Blocks();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean hidden;

    private float cell;
    private float boardX;
    private float boardY;
    private float nextX;   // the column with the pieces waiting
    private float statsX;  // the column with the score; the same as nextX when there is one column
    private float sideW;

    private String message;
    private long messageAt;

    BoardView(Ui ui, Engine game, Player player) {
        super(ui.context);
        this.ui = ui;
        this.game = game;
        this.player = player;
        setContentDescription(ui.t("title"));
    }

    /** Covers the pieces during a pause, so that it gives no time to think. */
    void setHidden(boolean hidden) {
        this.hidden = hidden;
        invalidate();
    }

    void say(String text) {
        message = text;
        messageAt = System.currentTimeMillis();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float pad = ui.dp(8);
        float least = ui.dp(66);
        float byHeight = (h - 2 * pad) / Engine.VISIBLE;
        boolean both = w - 4 * pad - 2 * ui.dp(84) >= byHeight * Engine.WIDTH;
        cell = (float) Math.floor(both ? byHeight : Math.min(byHeight, (w - 3 * pad - least) / Engine.WIDTH));
        float boardW = cell * Engine.WIDTH;
        boardY = (h - cell * Engine.VISIBLE) / 2;
        if (both) {
            sideW = Math.min(ui.dp(110), (w - 4 * pad - boardW) / 2);
            boardX = (w - boardW) / 2;
            statsX = boardX - pad - sideW;
            nextX = boardX + boardW + pad;
        } else {
            sideW = Math.min(ui.dp(96), w - 3 * pad - boardW);
            boardX = (w - boardW - pad - sideW) / 2;
            nextX = boardX + boardW + pad;
            statsX = nextX;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        drawWell(c);
        if (!hidden) {
            drawPieces(c);
        }
        drawSide(c);
        drawMessage(c);
    }

    private void drawWell(Canvas c) {
        float w = cell * Engine.WIDTH;
        float h = cell * Engine.VISIBLE;
        float edge = ui.dp(3);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ui.theme.line);
        c.drawRoundRect(boardX - edge, boardY - edge, boardX + w + edge, boardY + h + edge, edge * 2, edge * 2, paint);
        paint.setColor(ui.theme.deep);
        c.drawRect(boardX, boardY, boardX + w, boardY + h, paint);
        paint.setColor(ui.theme.line);
        paint.setAlpha(70);
        paint.setStrokeWidth(Math.max(1, ui.dp(0.75f)));
        for (int i = 1; i < Engine.WIDTH; i++) {
            c.drawLine(boardX + i * cell, boardY, boardX + i * cell, boardY + h, paint);
        }
        for (int i = 1; i < Engine.VISIBLE; i++) {
            c.drawLine(boardX, boardY + i * cell, boardX + w, boardY + i * cell, paint);
        }
    }

    private void drawPieces(Canvas c) {
        float w = cell * Engine.WIDTH;
        c.save();
        c.clipRect(boardX, boardY, boardX + w, boardY + cell * Engine.VISIBLE);
        for (int row = Engine.HIDDEN; row < Engine.HEIGHT; row++) {
            float y = rowY(row);
            boolean going = game.clearing() && game.isFull(row);
            float alpha = going ? 1 - game.clearProgress() : 1;
            for (int i = 0; i < Engine.WIDTH; i++) {
                if (game.at(row, i) != 0) {
                    blocks.block(c, boardX + i * cell, y, cell, game.at(row, i), alpha);
                }
            }
            if (going) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Theme.PAPER);
                paint.setAlpha(Math.round(200 * alpha));
                float in = w / 2 * game.clearProgress();
                c.drawRect(boardX + in, y, boardX + w - in, y + cell, paint);
            }
        }
        if (game.piece() != 0) {
            int[] cells = Engine.cells(game.piece(), game.turns());
            int landing = game.landingRow();
            for (int i = 0; i < 8; i += 2) {
                float x = boardX + (game.x() + cells[i]) * cell;
                if (landing != game.y()) {
                    blocks.outline(c, x, rowY(landing + cells[i + 1]), cell, ui.theme.mist);
                }
            }
            for (int i = 0; i < 8; i += 2) {
                blocks.block(c, boardX + (game.x() + cells[i]) * cell, rowY(game.y() + cells[i + 1]), cell, game.piece(), 1);
            }
        }
        c.restore();
    }

    private float rowY(int row) {
        return boardY + (row - Engine.HIDDEN) * cell;
    }

    /** Writes as large as asked, or smaller if the text would not fit the width. */
    private void write(Canvas c, String s, float x, float y, float size, int color, boolean bold, float width) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(color);
        paint.setTextSize(ui.dp(size));
        float w = paint.measureText(s);
        if (w > width) {
            paint.setTextSize(ui.dp(size) * width / w);
        }
        c.drawText(s, x, y, paint);
    }

    private void drawSide(Canvas c) {
        float height = cell * Engine.VISIBLE;
        float mid = nextX + sideW / 2;
        float small = Math.min(sideW / 5.4f, cell * 0.85f);
        float label = ui.dp(17);
        float y = boardY;

        float box = small * 3;
        write(c, ui.t("held"), mid, y + ui.dp(11), 13, ui.theme.mist, false, sideW);
        box(c, y + label, box);
        if (game.hold() != 0 && !hidden) {
            blocks.piece(c, mid, y + label + box / 2, small, game.hold(), game.canHold() ? 1 : 0.4f);
        }
        y += label + box + ui.dp(10);

        float step = small * 2.7f;
        box = step * Engine.NEXT + small * 0.5f;
        write(c, ui.t("next"), mid, y + ui.dp(11), 13, ui.theme.mist, false, sideW);
        box(c, y + label, box);
        if (!hidden) {
            int[] next = game.next();
            for (int i = 0; i < next.length; i++) {
                blocks.piece(c, mid, y + label + small * 0.25f + step * (i + 0.5f), small, next[i], 1);
            }
        }
        y += label + box + ui.dp(10);

        boolean one = statsX == nextX;
        float statsY = one ? y : boardY;
        float each = Math.min(ui.dp(46), (boardY + height - statsY) / 3);
        String[] names = {"score", game.mode == Engine.Mode.MARATHON ? "level" : "time", "lines"};
        String clock = game.mode == Engine.Mode.ULTRA
                ? Texts.clock(Engine.ULTRA_MS - game.elapsed() + 999) : Texts.clock(game.elapsed());
        String[] values = {ui.texts.number(game.score()),
                game.mode == Engine.Mode.MARATHON ? String.valueOf(game.level()) : clock,
                game.lines() + (game.mode == Engine.Mode.SPRINT ? "/" + Engine.SPRINT_LINES : "")};
        for (int i = 0; i < 3; i++) {
            float x = statsX + sideW / 2;
            write(c, ui.t(names[i]), x, statsY + each * i + ui.dp(12), 13, ui.theme.mist, false, sideW);
            write(c, values[i], x, statsY + each * i + ui.dp(31), 18, ui.theme.text, true, sideW);
        }
    }

    private void box(Canvas c, float y, float h) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ui.theme.deep);
        c.drawRoundRect(nextX, y, nextX + sideW, y + h, ui.dp(10), ui.dp(10), paint);
    }

    private void drawMessage(Canvas c) {
        long age = System.currentTimeMillis() - messageAt;
        if (message == null || age < 0 || age > MESSAGE_MS) {
            return;
        }
        float t = (float) age / MESSAGE_MS;
        int alpha = Math.round(255 * Math.min(1, (1 - t) * 3));
        float w = cell * Engine.WIDTH;
        float y = boardY + cell * (6 - t);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(ui.dp(22));
        float half = Math.min(w, paint.measureText(message) + ui.dp(32)) / 2;
        float mid = boardX + w / 2;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Theme.PAPER);
        paint.setAlpha(alpha);
        c.drawRoundRect(mid - half, y - ui.dp(28), mid + half, y + ui.dp(12), ui.dp(10), ui.dp(10), paint);
        write(c, message, mid, y, 22, Theme.INK & 0xFFFFFF | alpha << 24, true, w - ui.dp(12));
    }

    /* ---------- Touch ---------- */

    private VelocityTracker speed;
    private float downX;
    private float downY;
    private float fromX;    // where the next step is measured from
    private float fromY;
    private long downAt;
    private int startPiece; // a movement ends when its piece has landed
    private boolean dragged;
    private boolean stepped; // the finger has already moved the piece
    private boolean tracking;

    @SuppressLint("ClickableViewAccessibility") // the control buttons do the same things
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX();
        float y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = fromX = x;
                downY = fromY = y;
                downAt = e.getEventTime();
                startPiece = game.pieceCount();
                dragged = false;
                stepped = false;
                tracking = true;
                recycle();
                speed = VelocityTracker.obtain();
                speed.addMovement(e);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (tracking && speed != null) {
                    speed.addMovement(e);
                    drag(x, y);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (tracking && speed != null && startPiece == game.pieceCount()) {
                    speed.addMovement(e);
                    release(e, x, y);
                }
                recycle();
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                tracking = false; // a second finger here is an accident
                return true;
            case MotionEvent.ACTION_CANCEL:
                recycle();
                return true;
            default:
                return true;
        }
    }

    private void recycle() {
        if (speed != null) {
            speed.recycle();
            speed = null;
        }
    }

    private void drag(float x, float y) {
        if (startPiece != game.pieceCount()) {
            tracking = false;
            return;
        }
        float stepX = Math.max(cell, ui.dp(18));
        float stepY = Math.max(cell, ui.dp(18));
        if (Math.hypot(x - downX, y - downY) > ui.dp(10)) {
            dragged = true;
        }
        while (Math.abs(x - fromX) >= stepX && Math.abs(x - fromX) >= Math.abs(y - fromY)) {
            int way = x > fromX ? 1 : -1;
            player.move(way);
            stepped = true;
            fromX += way * stepX;
            fromY = y;
        }
        while (y - fromY >= stepY && y - fromY > Math.abs(x - fromX)) {
            player.step();
            stepped = true;
            fromY += stepY;
            fromX = x;
        }
    }

    private void release(MotionEvent e, float x, float y) {
        if (!dragged && Math.hypot(x - downX, y - downY) <= ui.dp(10)) {
            if (e.getEventTime() - downAt > 400) {
                return;
            }
            if (nextX <= x && x <= nextX + sideW && y < boardY + cell * 5) {
                player.hold();
            } else {
                player.rotate();
            }
            return;
        }
        speed.computeCurrentVelocity(1000);
        float vx = speed.getXVelocity();
        float vy = speed.getYVelocity();
        float dx = x - downX;
        float dy = y - downY;
        if (Math.abs(vx) > Math.abs(vy) && Math.abs(dx) > Math.abs(dy)) {
            if (!stepped) {
                player.move(dx > 0 ? 1 : -1); // a swipe too short to reach the next column
            }
        } else if (Math.abs(vy) < 1.5f * Math.abs(vx)) {
            return;
        } else if (vy > ui.dp(600) && dy > ui.dp(30)) {
            player.drop();
        } else if (vy < -ui.dp(200) && dy < -ui.dp(24)) {
            player.rotate();
        }
    }
}
