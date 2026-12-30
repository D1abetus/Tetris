package fi.tetris.peli;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/** Draws the squares that pieces are made of. */
final class Blocks {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private static int mix(int a, int b, float part) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * part),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * part),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * part));
    }

    void block(Canvas c, float x, float y, float size, int piece, float alpha) {
        int color = Theme.PIECE[piece];
        int a = Math.round(255 * alpha);
        float gap = size * 0.03f;
        float r = size * 0.16f;
        float edge = size * 0.11f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(mix(color, Color.BLACK, 0.3f));
        paint.setAlpha(a);
        c.drawRoundRect(x + gap, y + gap, x + size - gap, y + size - gap, r, r, paint);
        paint.setColor(mix(color, Color.WHITE, 0.35f));
        paint.setAlpha(a);
        c.drawRoundRect(x + gap, y + gap, x + size - gap, y + size - gap - edge, r, r, paint);
        paint.setColor(color);
        paint.setAlpha(a);
        c.drawRoundRect(x + gap, y + gap + edge * 0.7f, x + size - gap, y + size - gap - edge, r, r, paint);
    }

    void outline(Canvas c, float x, float y, float size, int color) {
        float w = Math.max(1.5f, size * 0.07f);
        float in = size * 0.05f + w / 2;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(w);
        paint.setColor(color);
        c.drawRoundRect(x + in, y + in, x + size - in, y + size - in, size * 0.14f, size * 0.14f, paint);
    }

    /** A whole piece with its middle at the given point. */
    void piece(Canvas c, float midX, float midY, float size, int piece, float alpha) {
        int[] cells = Engine.cells(piece, 0);
        int left = 9;
        int right = 0;
        int top = 9;
        int bottom = 0;
        for (int i = 0; i < 8; i += 2) {
            left = Math.min(left, cells[i]);
            right = Math.max(right, cells[i] + 1);
            top = Math.min(top, cells[i + 1]);
            bottom = Math.max(bottom, cells[i + 1] + 1);
        }
        float x = midX - (left + right) * size / 2;
        float y = midY - (top + bottom) * size / 2;
        for (int i = 0; i < 8; i += 2) {
            block(c, x + cells[i] * size, y + cells[i + 1] * size, size, piece, alpha);
        }
    }

    /** A picture made of blocks: rows of piece numbers, with a space for an empty square. */
    static final class Picture extends View {
        private final Blocks blocks = new Blocks();
        private final String[] rows;

        Picture(Context context, String... rows) {
            super(context);
            this.rows = rows;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(Canvas c) {
            int columns = rows[0].length();
            float size = Math.min((float) getWidth() / columns, (float) getHeight() / (rows.length + 0.5f));
            float x = (getWidth() - columns * size) / 2;
            float y = (getHeight() - rows.length * size) / 2;
            for (int r = 0; r < rows.length; r++) {
                for (int i = 0; i < columns; i++) {
                    if (rows[r].charAt(i) != ' ') {
                        blocks.block(c, x + i * size, y + r * size, size, rows[r].charAt(i) - '0', 1);
                    }
                }
            }
        }
    }
}
