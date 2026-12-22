package com.quizapp.model;

import java.time.LocalDateTime;

// S12: one time a student left the test (window or phone page) for more than 2 seconds, in SERVER time.
// A flag of "suspected cheating": evidence for the teacher to look at, not proof.
public record FocusEvent(int attemptId, LocalDateTime leftAt, LocalDateTime backAt, int secondsAway) { }
