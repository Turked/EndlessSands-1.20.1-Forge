package net.MechGaming.EndlessSands.client;

/** Deterministic input/timing checks; no game window or additional test dependency needed. */
public final class AdvancementDescriptionScrollTest {
    private static final Object FIRST = new Object();
    private static final Object SECOND = new Object();
    private static final AdvancementDescriptionScroll.HoverArea AREA =
            new AdvancementDescriptionScroll.HoverArea(10, 20, 36, 46);

    public static void main(String[] args) {
        shortDescriptionsStayVanilla();
        fifthRowEnablesAutomaticScrolling();
        manualScrollingPausesUntilHoverEnds();
        wheelAtEndStopStillPauses();
        leavingBetweenFramesResets();
        switchingAdvancementsResets();
        hoveringNothingResets();
        fractionalWheelInputIsPreserved();
        zeroWheelInputDoesNotPause();
        changedLayoutAndScreenResetStartAtTop();
        System.out.println("All 10 advancement description scrolling checks passed.");
    }

    private static void shortDescriptionsStayVanilla() {
        for (int rows : new int[]{0, 1, 4}) {
            var scroll = new AdvancementDescriptionScroll();
            hover(scroll, FIRST, rows, 0);
            hover(scroll, FIRST, rows, 30_000);
            equal(0, scroll.offset(), "Four or fewer description rows must not move");
            check(!scroll.mouseScrolled(20, 30, -1, 30_000), "Short descriptions must not consume the wheel");
        }
    }

    private static void fifthRowEnablesAutomaticScrolling() {
        var scroll = new AdvancementDescriptionScroll();
        hover(scroll, FIRST, 5, 0);
        hover(scroll, FIRST, 5, 1_999);
        equal(0, scroll.offset(), "The initial four rows need a reading pause");
        hover(scroll, FIRST, 5, 2_750);
        equal(4.5, scroll.offset(), "Automatic scrolling must move smoothly between rows");
        hover(scroll, FIRST, 5, 3_500);
        equal(9, scroll.offset(), "The final row must become completely visible");
        hover(scroll, FIRST, 5, 5_499);
        equal(9, scroll.offset(), "The last four rows need a reading pause");
        hover(scroll, FIRST, 5, 5_500);
        equal(0, scroll.offset(), "Automatic scrolling must return to the beginning");
    }

    private static void manualScrollingPausesUntilHoverEnds() {
        var scroll = new AdvancementDescriptionScroll();
        hover(scroll, FIRST, 8, 0);
        hover(scroll, FIRST, 8, 3_500);
        check(scroll.mouseScrolled(20, 30, -1, 3_500), "The hovered description must consume wheel input");
        equal(18, scroll.offset(), "Wheel down must continue from the automatic position");
        hover(scroll, FIRST, 8, 100_000);
        equal(18, scroll.offset(), "Hovering and rendering must not restart automatic scrolling");
        scroll.mouseScrolled(20, 30, 1, 100_000);
        equal(9, scroll.offset(), "Wheel up must move toward the start");
        scroll.mouseScrolled(20, 30, -100, 100_000);
        equal(36, scroll.offset(), "Wheel down must stop with the final four rows visible");
        scroll.mouseScrolled(20, 30, 100, 100_000);
        equal(0, scroll.offset(), "Wheel up must stop at the first row");
    }

    private static void wheelAtEndStopStillPauses() {
        var scroll = new AdvancementDescriptionScroll();
        hover(scroll, FIRST, 5, 0);
        scroll.mouseScrolled(20, 30, 1, 0);
        hover(scroll, FIRST, 5, 3_500);
        equal(0, scroll.offset(), "Wheel up at the start must also disable automatic scrolling");
        scroll.mouseMoved(100, 100);
        hover(scroll, FIRST, 5, 10_000);
        hover(scroll, FIRST, 5, 13_500);
        equal(9, scroll.offset(), "Hovering again must restore automatic scrolling");
        scroll.mouseScrolled(20, 30, -1, 13_500);
        hover(scroll, FIRST, 5, 15_500);
        equal(9, scroll.offset(), "Wheel down at the bottom must prevent automatic looping");
    }

    private static void leavingBetweenFramesResets() {
        var scroll = new AdvancementDescriptionScroll();
        hover(scroll, FIRST, 8, 0);
        scroll.mouseScrolled(20, 30, -2, 0);
        scroll.mouseMoved(37, 30);
        scroll.mouseMoved(20, 30);
        hover(scroll, FIRST, 8, 1_000);
        equal(0, scroll.offset(), "Leaving and returning before the next frame must reset scrolling");
        hover(scroll, FIRST, 8, 4_500);
        equal(9, scroll.offset(), "Returning must enable automatic scrolling again");
        check(!scroll.mouseScrolled(100, 100, -1, 4_500), "Wheel input outside the icon must not be captured");
    }

    private static void switchingAdvancementsResets() {
        var scroll = new AdvancementDescriptionScroll();
        hover(scroll, FIRST, 8, 0);
        scroll.mouseScrolled(20, 30, -2, 0);
        hover(scroll, SECOND, 8, 1_000);
        equal(0, scroll.offset(), "Another advancement must start at its own first row");
        hover(scroll, SECOND, 8, 4_500);
        equal(9, scroll.offset(), "Manual mode must not carry over to another advancement");
        hover(scroll, FIRST, 8, 5_000);
        equal(0, scroll.offset(), "Returning to the previous advancement must start fresh");
    }

    private static void hoveringNothingResets() {
        var scroll = new AdvancementDescriptionScroll();
        hover(scroll, FIRST, 8, 0);
        scroll.mouseScrolled(20, 30, -2, 0);
        scroll.beginFrame();
        scroll.endFrame();
        check(!scroll.mouseScrolled(20, 30, -1, 100), "An old hover must not consume wheel input");
        hover(scroll, FIRST, 8, 1_000);
        hover(scroll, FIRST, 8, 4_500);
        equal(9, scroll.offset(), "A frame without a hovered advancement must clear manual mode");
    }

    private static void fractionalWheelInputIsPreserved() {
        var scroll = new AdvancementDescriptionScroll();
        hover(scroll, FIRST, 5, 0);
        scroll.mouseScrolled(20, 30, -0.25, 0);
        equal(2.25, scroll.offset(), "Trackpad input must not be rounded away");
        scroll.mouseScrolled(20, 30, 0.25, 0);
        equal(0, scroll.offset(), "Fractional scrolling must work in both directions");
    }

    private static void zeroWheelInputDoesNotPause() {
        var scroll = new AdvancementDescriptionScroll();
        hover(scroll, FIRST, 5, 0);
        check(!scroll.mouseScrolled(20, 30, 0, 0), "Zero wheel movement must not be consumed");
        hover(scroll, FIRST, 5, 3_500);
        equal(9, scroll.offset(), "Zero wheel movement must not disable automatic scrolling");
    }

    private static void changedLayoutAndScreenResetStartAtTop() {
        var scroll = new AdvancementDescriptionScroll();
        hover(scroll, FIRST, 8, 0);
        scroll.mouseScrolled(20, 30, -4, 0);
        hover(scroll, FIRST, 5, 1_000);
        equal(0, scroll.offset(), "Rewrapped text must not retain an invalid old offset");
        scroll.mouseScrolled(20, 30, -1, 1_000);
        scroll.reset();
        hover(scroll, FIRST, 5, 2_000);
        equal(0, scroll.offset(), "Changing tabs or reopening the screen must start at the top");
        hover(scroll, FIRST, 5, 5_500);
        equal(9, scroll.offset(), "Screen reset must also clear manual mode");
    }

    private static void hover(AdvancementDescriptionScroll scroll, Object advancement, int rows, long now) {
        scroll.beginFrame();
        scroll.hover(advancement, rows, AREA, now);
        scroll.endFrame();
    }

    private static void equal(double expected, double actual, String message) {
        check(Math.abs(expected - actual) < 0.0001D, message + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
