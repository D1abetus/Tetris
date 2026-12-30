package fi.tetris.peli;

import android.annotation.SuppressLint;
import android.graphics.drawable.Drawable;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One game on the screen: the board, the control buttons and the clock that runs them. */
final class GameScreen implements BoardView.Player, Choreographer.FrameCallback {
    private static final int REPEAT_AFTER = 170; // ms that left or right is held before it repeats
    private static final int REPEAT_EVERY = 45;

    final Engine game;
    private final MainActivity app;
    private final Ui ui;
    private BoardView board;
    private boolean running;
    private long lastFrame;
    private int seenPiece;
    private int seenLevel;

    private int heldWay;        // -1 left, 1 right, 0 neither
    private boolean leftDown;
    private boolean rightDown;
    private double heldMs;

    GameScreen(MainActivity app, Engine game) {
        this.app = app;
        this.ui = app.ui;
        this.game = game;
        seenPiece = game.pieceCount();
        seenLevel = game.level();
    }

    /* ---------- Layout ---------- */

    View build(boolean wide) {
        board = new BoardView(ui, game, this);
        board.setHidden(!running);
        boolean buttons = app.store.isOn("buttons");
        LinearLayout page = wide ? ui.row() : ui.column();
        if (!wide) {
            page.addView(bar(), ui.size(Ui.FILL, Ui.WRAP));
            page.addView(board, new LinearLayout.LayoutParams(Ui.FILL, 0, 1));
            if (buttons) {
                LinearLayout controls = ui.column();
                controls.setBackgroundColor(ui.theme.deep);
                controls.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
                controls.addView(controls(leftControl(), rightControl(), rotateControl()), ui.size(Ui.FILL, ui.dp(62)));
                controls.addView(controls(holdControl(), downControl(), dropControl()), ui.size(Ui.FILL, ui.dp(62)));
                page.addView(controls, ui.size(Ui.FILL, Ui.WRAP));
            }
            return page;
        }
        LinearLayout first = ui.column();
        first.setBackgroundColor(ui.theme.deep);
        first.addView(bar(), ui.size(Ui.FILL, Ui.WRAP));
        page.addView(first, ui.size(ui.dp(buttons ? 160 : 130), Ui.FILL));
        page.addView(board, ui.share(1, Ui.FILL));
        if (buttons) {
            first.addView(new View(ui.context), new LinearLayout.LayoutParams(Ui.FILL, 0, 1));
            first.addView(controls(holdControl(), downControl()), ui.size(Ui.FILL, ui.dp(84)));
            first.addView(controls(leftControl(), rightControl()), ui.size(Ui.FILL, ui.dp(96)));
            LinearLayout second = ui.column();
            second.setBackgroundColor(ui.theme.deep);
            second.setGravity(Gravity.BOTTOM);
            second.addView(controls(dropControl()), ui.size(Ui.FILL, ui.dp(84)));
            second.addView(controls(rotateControl()), ui.size(Ui.FILL, ui.dp(96)));
            page.addView(second, ui.size(ui.dp(120), Ui.FILL));
        }
        return page;
    }

    private View bar() {
        LinearLayout bar = ui.row();
        bar.setPadding(ui.dp(12), 0, ui.dp(4), 0);
        TextView name = ui.text(ui.t(game.mode.name()), 16, ui.theme.text, true);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(name, ui.share(1, Ui.WRAP));
        ImageView pause = new ImageView(ui.context);
        pause.setImageDrawable(icon(R.drawable.ic_pause));
        pause.setScaleType(ImageView.ScaleType.CENTER);
        pause.setContentDescription(ui.t("pause"));
        pause.setBackground(ui.pressable(null, 24));
        Ui.asButton(pause);
        pause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                app.pauseGame();
            }
        });
        bar.addView(pause, ui.size(ui.dp(48), ui.dp(48)));
        return bar;
    }

    private Drawable icon(int id) {
        Drawable d = ui.context.getDrawable(id).mutate();
        d.setTint(ui.theme.text);
        return d;
    }

    private LinearLayout controls(View... views) {
        LinearLayout l = ui.row();
        for (View v : views) {
            l.addView(v, Ui.margins(ui.share(1, Ui.FILL), ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3)));
        }
        return l;
    }

    private interface Press {
        void press(boolean down);
    }

    /** A control acts when it is touched, not when the finger is lifted. */
    @SuppressLint("ClickableViewAccessibility") // the click listener serves screen readers
    private View control(int icon, String name, final Press press) {
        LinearLayout v = ui.column();
        v.setGravity(Gravity.CENTER);
        ImageView image = new ImageView(ui.context);
        image.setImageDrawable(icon(icon));
        v.addView(image, ui.size(ui.dp(26), ui.dp(26)));
        TextView label = ui.text(ui.t(name), 13, ui.theme.mist, false);
        label.setSingleLine(true);
        v.addView(label, ui.size(Ui.WRAP, Ui.WRAP));
        v.setBackground(ui.pressable(ui.shape(ui.theme.table, 12), 12));
        v.setContentDescription(ui.t(name));
        Ui.asButton(v);
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                int action = e.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    view.setPressed(true);
                    if (running) {
                        buzz(HapticFeedbackConstants.KEYBOARD_TAP);
                    }
                    press.press(true);
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    view.setPressed(false);
                    press.press(false);
                }
                return true;
            }
        });
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                press.press(true);
                press.press(false);
            }
        });
        return v;
    }

    private View leftControl() {
        return control(R.drawable.ic_left, "left", new Press() {
            @Override
            public void press(boolean down) {
                leftDown = down;
                holdWay(down ? -1 : rightDown ? 1 : 0, down);
            }
        });
    }

    private View rightControl() {
        return control(R.drawable.ic_right, "right", new Press() {
            @Override
            public void press(boolean down) {
                rightDown = down;
                holdWay(down ? 1 : leftDown ? -1 : 0, down);
            }
        });
    }

    private void holdWay(int way, boolean move) {
        if (way != heldWay) {
            heldWay = way;
            heldMs = 0;
        }
        if (move) {
            move(way);
        }
    }

    private View downControl() {
        return control(R.drawable.ic_down, "down", new Press() {
            @Override
            public void press(boolean down) {
                if (down) {
                    step();
                }
                game.soft = down;
            }
        });
    }

    private View rotateControl() {
        return control(R.drawable.ic_rotate, "rotate", new Press() {
            @Override
            public void press(boolean down) {
                if (down) {
                    GameScreen.this.rotate();
                }
            }
        });
    }

    private View dropControl() {
        return control(R.drawable.ic_drop, "drop", new Press() {
            @Override
            public void press(boolean down) {
                if (down) {
                    GameScreen.this.drop();
                }
            }
        });
    }

    private View holdControl() {
        return control(R.drawable.ic_hold, "hold", new Press() {
            @Override
            public void press(boolean down) {
                if (down) {
                    GameScreen.this.hold();
                }
            }
        });
    }

    /* ---------- Moves ---------- */

    @Override
    public void move(int dx) {
        if (running && game.move(dx)) {
            board.invalidate();
        }
    }

    @Override
    public void step() {
        if (running && game.step()) {
            board.invalidate();
        }
    }

    @Override
    public void rotate() {
        if (running && game.rotate(true)) {
            board.invalidate();
        }
    }

    @Override
    public void drop() {
        if (running && game.drop()) {
            buzz(HapticFeedbackConstants.VIRTUAL_KEY);
            react();
        }
    }

    @Override
    public void hold() {
        if (running && game.swap()) {
            react();
        }
    }

    private void buzz(int kind) {
        if (app.store.isOn("vibration")) {
            board.performHapticFeedback(kind);
        }
    }

    /* ---------- Time ---------- */

    void start() {
        if (running || game.end() != Engine.End.NONE) {
            return;
        }
        running = true;
        lastFrame = 0;
        board.setHidden(false);
        app.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Choreographer.getInstance().postFrameCallback(this);
    }

    void stop() {
        running = false;
        leftDown = rightDown = false;
        heldWay = 0;
        game.soft = false;
        Choreographer.getInstance().removeFrameCallback(this);
        app.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        board.setHidden(game.end() == Engine.End.NONE);
    }

    boolean isRunning() {
        return running;
    }

    @Override
    public void doFrame(long now) {
        if (!running) {
            return;
        }
        double ms = lastFrame == 0 ? 0 : Math.min(100, (now - lastFrame) / 1e6);
        lastFrame = now;
        advance(ms);
        if (running) {
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    void advance(double ms) {
        if (heldWay != 0) {
            heldMs += ms;
            while (heldMs >= REPEAT_AFTER) {
                heldMs -= REPEAT_EVERY;
                game.move(heldWay);
            }
        }
        game.tick(ms);
        react();
    }

    /** Shows what the latest move or moment brought. */
    private void react() {
        board.invalidate();
        if (game.clearing() && seenPiece != -1) {
            seenPiece = -1; // told once for each clearing
            buzz(HapticFeedbackConstants.LONG_PRESS);
            board.say((game.lastLines() == 4 ? "Tetris! " : "") + "+" + ui.texts.number(game.lastGain()));
        } else if (!game.clearing()) {
            seenPiece = game.pieceCount();
        }
        if (game.level() != seenLevel) {
            seenLevel = game.level();
            board.say(ui.texts.get("levelN", seenLevel));
        }
        if (game.end() != Engine.End.NONE) {
            stop();
            app.gameEnded();
        }
    }
}
