package com.quizapp.service;

import java.time.Duration;
import java.time.LocalDateTime;

// The exam clock (MySQL's time), kept on this laptop so we don't ask the server every second.
// Asked once: "what time is it?" Then we remember how far this laptop's clock is off (the offset)
// and add that offset to the laptop's clock whenever someone asks for the time.
// Like setting your watch by the school bell once, then just reading your watch.
public class ServerClock {

    private final Duration offset;   // server time minus this laptop's time (can be negative)

    public ServerClock(LocalDateTime serverNow) {
        this(serverNow, LocalDateTime.now());
    }

    // Used by tests, so they can choose the laptop's time too.
    ServerClock(LocalDateTime serverNow, LocalDateTime laptopNow) {
        this.offset = Duration.between(laptopNow, serverNow);
    }

    // The server's time right now, worked out without contacting the server.
    public LocalDateTime now() {
        return LocalDateTime.now().plus(offset);
    }

    Duration getOffset() {
        return offset;
    }
}
