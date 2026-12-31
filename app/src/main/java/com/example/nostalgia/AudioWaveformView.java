package com.example.nostalgia;

// ---- Imports: Android framework classes used for drawing and the view system ----
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * A lightweight decorative audio waveform with playback progress.
 * Draws a row of rounded bars. Bars left of the progress point use the "played" color,
 * and the rest use the "remaining" color. While playing, the bars animate in a wave pattern.
 */
public class AudioWaveformView extends View {

    // Paints (reused every frame to avoid allocating objects during drawing)
    // Paint for bars that have already been played.
    private final Paint playedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Paint for bars that have not been played yet.
    private final Paint remainingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Relative height of each bar (0.0 to 1.0). The fixed values give the waveform an uneven, natural look.
    private final float[] levels = {.28f, .48f, .72f, .40f, .86f, .58f, .32f, .68f, .92f, .46f, .74f, .35f, .60f, .84f, .42f, .70f,
                                    .96f, .52f, .30f, .64f, .82f, .44f, .72f, .36f, .88f, .56f, .28f, .66f, .80f, .46f, .94f, .38f
    };

    // State
    // Playback position from 0.0 (start) to 1.0 (end).
    private float progress = 0f;

    // Whether audio is currently playing. Controls the wave animation.
    private boolean playing = false;

    // Animation phase, advanced each frame while playing so the bars appear to move.
    private float phase = 0f;

    // Constructors
    // Android may create the view in code (first constructor) or from XML (the other two).
    // All of them run the same setup in init().

    public AudioWaveformView(Context context) {
        super(context);
        init();
    }

    public AudioWaveformView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public AudioWaveformView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    /**
     * Shared setup called by every constructor.
     * Sets the bar colors and the layer type.
     */
    private void init() {
        // Played bars: olive green (ARGB, 0xFF = fully opaque).
        playedPaint.setColor(0xFF7E8C69);
        // Remaining bars: pale grey-green.
        remainingPaint.setColor(0xFFD8DCCF);
        // Use software rendering for this view. Software rendering is often used
        // when drawing with certain effects or when hardware rendering is unreliable.
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    // Public API

    /**
     * Sets the playback position and redraws the view.
     *
     * @param value progress from 0.0 to 1.0. Values outside this range are clamped.
     */
    public void setProgress(float value) {
        progress = Math.max(0f, Math.min(1f, value));
        invalidate(); // request a redraw
    }

    /**
     * Turns the wave animation on or off and redraws the view.
     *
     * @param value true while audio is playing, false otherwise.
     */
    public void setPlaying(boolean value) {
        playing = value;
        invalidate(); // request a redraw
    }

    // ---- Drawing ----

    /**
     * Draws all the bars. Called by Android each time the view needs to be redrawn.
     */
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        // Nothing to draw if there are no bar levels.
        if (levels.length == 0) return;

        // Size of the view in pixels.
        float totalWidth = getWidth();
        float totalHeight = getHeight();

        // Space between bars (3 dp, converted to pixels).
        float gap = dp(3);

        // Width of each bar. Shared equally across the view after subtracting the gaps.
        // Never narrower than 2 dp so bars stay visible.
        float barWidth = Math.max(dp(2), (totalWidth - gap * (levels.length - 1)) / levels.length);

        // Vertical center line, which bars grow up and down from.
        float centerY = totalHeight / 2f;

        // Tallest possible bar: 88% of the view height, leaving some margin at the top and bottom.
        float maxBarHeight = totalHeight * .88f;

        // X position of the playback point. Bars left of this point are drawn as "played".
        float playedUntil = totalWidth * progress;

        // Draw each bar from left to right.
        for (int i = 0; i < levels.length; i++) {

            // Animation multiplier for this bar.
            // While playing, a sine wave shifts each bar's height between 84% and 100%.
            // The offset (i * 0.55) makes neighboring bars rise and fall out of step, giving a wave.
            // When not playing, the multiplier is 1 (no animation).
            float dynamic = playing
                    ? (float) (0.84 + 0.16 * Math.sin(phase + i * 0.55))
                    : 1f;

            // Final bar height: scaled by the bar's level and the animation.
            // Never shorter than 4 dp so every bar is visible.
            float barHeight = Math.max(dp(4), maxBarHeight * levels[i] * dynamic);

            // Left edge of this bar. Each bar starts after the previous bar plus a gap.
            float left = i * (barWidth + gap);

            // Top edge, positioned so the bar is centered vertically.
            float top = centerY - barHeight / 2f;

            // Rectangle that defines this bar's position and size.
            RectF rect = new RectF(left, top, left + barWidth, centerY + barHeight / 2f);

            // Draw a rounded bar. The corner radius is half the bar width, which makes the ends fully round.
            // The bar uses the "played" paint if its center is at or before the playback point,
            // and the "remaining" paint otherwise.
            canvas.drawRoundRect(
                    rect,
                    barWidth / 2f,
                    barWidth / 2f,
                    left + barWidth / 2f <= playedUntil ? playedPaint : remainingPaint
            );
        }

        // If playing, advance the animation and schedule the next frame.
        if (playing) {
            phase += .22f;              // move the wave forward a little each frame
            postInvalidateDelayed(90);  // redraw after 90 ms (roughly 11 frames per second)
        }
    }

    // ---- Helpers ----

    /**
     * Converts density-independent pixels (dp) to actual screen pixels.
     * This keeps sizes consistent across screens with different densities.
     *
     * @param value size in dp
     * @return size in pixels
     */
    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}