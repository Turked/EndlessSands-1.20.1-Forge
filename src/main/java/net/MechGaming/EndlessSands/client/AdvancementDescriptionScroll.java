package net.MechGaming.EndlessSands.client;

/** Scrolls already-wrapped description rows without changing vanilla's text layout. */
public final class AdvancementDescriptionScroll {
    public static final int VISIBLE_ROWS = 4;
    public static final int ROW_HEIGHT = 9;
    private static final long READ_PAUSE_MILLIS = 2_000L;
    private static final double PIXELS_PER_MILLISECOND = 0.006D;

    private Object hoveredAdvancement;
    private HoverArea hoverArea;
    private long hoverStarted;
    private int maxOffset;
    private double offset;
    private boolean manual;
    private boolean shownThisFrame;

    public interface Host {
        AdvancementDescriptionScroll endlessSands$descriptionScroll();
    }

    /** Screen coordinates, intersected with the visible advancement tree. */
    public record HoverArea(int left, int top, int right, int bottom) {
        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= left && mouseX <= right && mouseY >= top && mouseY <= bottom;
        }
    }

    public void beginFrame() {
        shownThisFrame = false;
    }

    public void hover(Object advancement, int wrappedRows, HoverArea area, long now) {
        int newMaxOffset = Math.max(0, wrappedRows - VISIBLE_ROWS) * ROW_HEIGHT;
        if (hoveredAdvancement != advancement || maxOffset != newMaxOffset) {
            reset();
            hoveredAdvancement = advancement;
            hoverStarted = now;
            maxOffset = newMaxOffset;
        }
        hoverArea = area;
        shownThisFrame = true;
        update(now);
    }

    public void endFrame() {
        if (!shownThisFrame) reset();
    }

    public void mouseMoved(double mouseX, double mouseY) {
        if (hoverArea != null && !hoverArea.contains(mouseX, mouseY)) reset();
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta, long now) {
        mouseMoved(mouseX, mouseY);
        if (hoveredAdvancement == null || maxOffset == 0 || delta == 0.0D) return false;

        update(now);
        // Even a wheel movement against an end stop disables automatic scrolling.
        manual = true;
        offset = Math.max(0.0D, Math.min(maxOffset, offset - delta * ROW_HEIGHT));
        return true;
    }

    public double offset() {
        return offset;
    }

    public void reset() {
        hoveredAdvancement = null;
        hoverArea = null;
        hoverStarted = 0L;
        maxOffset = 0;
        offset = 0.0D;
        manual = false;
        shownThisFrame = false;
    }

    private void update(long now) {
        if (manual || maxOffset == 0) return;

        double travelTime = maxOffset / PIXELS_PER_MILLISECOND;
        double cycleTime = READ_PAUSE_MILLIS * 2.0D + travelTime;
        double elapsed = Math.max(0L, now - hoverStarted) % cycleTime;
        offset = Math.max(0.0D, Math.min(maxOffset,
                (elapsed - READ_PAUSE_MILLIS) * PIXELS_PER_MILLISECOND));
    }
}
