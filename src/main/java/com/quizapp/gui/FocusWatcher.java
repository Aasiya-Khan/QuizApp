package com.quizapp.gui;

import java.awt.Frame;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

// S12: notices when the student leaves the test window and when they come back (GUI layer: it only WATCHES;
// the server decides what counts). Two signals:
//   - WindowFocusListener: the window lost / gained the keyboard focus (another app was clicked, Alt-Tab, Cmd-Tab).
//   - WindowStateListener: the window was minimised (iconified) or restored.
// Each time away is reported once, when the student is back, as (leftAt, backAt) on this laptop's clock.
// Blips are reported too; the server ignores 2 seconds or less (one threshold, in FocusRules).
// All methods run on Swing's event thread, so no locking is needed.
final class FocusWatcher extends WindowAdapter {

    interface Reporter {
        void away(long leftAt, long backAt);
    }

    private final Window window;
    private final Reporter reporter;
    private boolean watching;
    private long leftAt = -1;   // -1 = the student is in the test window right now

    FocusWatcher(Window window, Reporter reporter) {
        this.window = window;
        this.reporter = reporter;
        window.addWindowFocusListener(this);
        window.addWindowStateListener(this);
    }

    void start() {
        watching = true;
        leftAt = -1;
    }

    // The test is over (Submit, or the time ran out). Still away at this moment? Then that time is reported now,
    // with "now" as the moment they came back (the server counts it only until the deadline).
    void stop() {
        if (watching && leftAt >= 0) {
            reporter.away(leftAt, System.currentTimeMillis());
        }
        watching = false;
        leftAt = -1;
    }

    @Override
    public void windowLostFocus(WindowEvent e) {
        // The opposite window is the one that got the focus. If it is one of OUR windows (e.g. the "Submit quiz?"
        // dialog), the student is still in the test. null = another app has it.
        if (e.getOppositeWindow() == null) {
            left();
        }
    }

    @Override
    public void windowGainedFocus(WindowEvent e) {
        back();
    }

    @Override
    public void windowStateChanged(WindowEvent e) {
        boolean minimisedNow = (e.getNewState() & Frame.ICONIFIED) != 0;
        boolean minimisedBefore = (e.getOldState() & Frame.ICONIFIED) != 0;
        if (minimisedNow) {
            left();
        } else if (minimisedBefore && window.isFocused()) {
            back();
        }
    }

    private void left() {
        if (watching && leftAt < 0) {
            leftAt = System.currentTimeMillis();
        }
    }

    private void back() {
        if (watching && leftAt >= 0) {
            long left = leftAt;
            leftAt = -1;
            reporter.away(left, System.currentTimeMillis());
        }
    }
}
