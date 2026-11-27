/*
 * Kuroko Minimal 2 Pill Add-on for Morphe.
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * An OPTIONAL additive extension, leaving Morphe's own sources unchanged.
 * This class is built into the same extensions/youtube module as the official
 * MinimalMiniplayerPatch. It only adjusts a Rect and a GlassCapsuleDrawable.
 */
package app.morphe.extension.youtube.patches;

import android.graphics.Rect;

import app.morphe.extension.shared.settings.preference.SeekBarPreference;
import app.morphe.extension.shared.ui.Dim;
import app.morphe.extension.shared.ui.glass.GlassCapsuleDrawable;
import app.morphe.extension.youtube.settings.Settings;

/** Style-only tweaks for Morphe's Minimal 2 miniplayer; no extra overlay or player. */
@SuppressWarnings("unused")
public final class Minimal2PillAddon {
    private Minimal2PillAddon() {}

    // Avoid new allocations on each layout frame.
    private static final int[] NAVIGATION_SPAN = new int[2];

    /** The miniplayer and navbar share the same glass fill/opacity; remove only the rim. */
    public static void removeRim(GlassCapsuleDrawable glass) {
        if (glass == null || !isEnabled()) return;
        final float opacityScale =
                SeekBarPreference.clampToRange(Settings.NAVIGATION_BAR_GLASS_OPACITY) / 50f;
        glass.setStyle(opacityScale, false, 0f);
    }

    /** Convert the existing 16 dp corner into a true capsule corner, without altering height. */
    public static float pillRadius(float height, float original) {
        if (!isEnabled()) return original;
        return Math.max(0f, height / 2f);
    }

    /**
     * Mutates only the MINIMAL_BAR_2 resting bounds, *after* Morphe has calculated them.
     * 0 dp = the exact current navbar capsule width, otherwise use the patch-time dp value.
     * The miniplayer's height, vertical position, player logic and gestures are unchanged.
     *
     * Assumption: horizontal center of miniplayer and navbar are equal in the current
     * phone layout. Morphe's full width and window-inset logic remains authoritative.
     */
    public static void adjustWidth(Rect bar, Rect availableSpan, int configuredWidthDp) {
        if (bar == null || availableSpan == null || !isEnabled()) return;

        int requestedWidth;
        if (configuredWidthDp > 0) {
            requestedWidth = Dim.dp(configuredWidthDp);
        } else {
            if (!YouTubeGlassNavigationBar.getCapsuleSpanInWindow(NAVIGATION_SPAN)) return;
            requestedWidth = NAVIGATION_SPAN[1] - NAVIGATION_SPAN[0];
        }

        // Keep the entire bar inside the parent view, even in split-screen or with cutouts.
        final int safeMargin = Dim.dp(8);
        final int availableWidth = availableSpan.width() - (2 * safeMargin);
        if (availableWidth <= 0 || requestedWidth <= 0) return;
        final int width = Math.min(requestedWidth, availableWidth);
        final int center = availableSpan.centerX();
        final int left = center - width / 2;
        bar.set(left, bar.top, left + width, bar.bottom);
    }

    private static boolean isEnabled() {
        return MinimalMiniplayerPatch.isGlass()
                && !Settings.MINIPLAYER_DOCKED.get()
                && MiniplayerPatch.getCurrentMiniplayerType()
                        == MiniplayerPatch.MiniplayerType.MINIMAL_BAR_2;
    }
}
