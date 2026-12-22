package com.quizapp.model;

import java.util.List;

// S12: all the flags of one attempt in short: how many times the student left, and for how long in total.
public record FocusSummary(int count, int totalSeconds) {

    public static final FocusSummary NONE = new FocusSummary(0, 0);

    public static FocusSummary of(List<FocusEvent> events) {
        int total = 0;
        for (FocusEvent e : events) {
            total += e.secondsAway();
        }
        return new FocusSummary(events.size(), total);
    }
}
