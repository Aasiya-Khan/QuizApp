package com.quizapp.model;

import java.time.LocalDateTime;

// S11: one student on the Live page for one test. status is one of
// NOT_STARTED, LOGGED_IN, WRITING, DISCONNECTED, TIME_UP (started, time over, never submitted), SUBMITTED.
// S12: flags / awaySeconds = how often and how long the student left the test ("suspected cheating"); 0 if never.
public record LiveRow(String studentId, String name, String status, Integer attemptId, LocalDateTime deadline,
                      Integer answered, Integer score, Integer total, int flags, int awaySeconds) { }
