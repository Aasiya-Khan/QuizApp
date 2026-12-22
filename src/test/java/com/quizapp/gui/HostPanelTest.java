package com.quizapp.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

// S13: the firewall banner shows only the first step; the full steps are behind "Students can't connect?".
class HostPanelTest {

    @Test
    void bannerShowsTheFirstStepOnly() {
        assertEquals("Click Allow.", HostPanel.firstSentence("Click Allow. If students can't connect: open settings."));
        assertEquals("The firewall may block students.",
                HostPanel.firstSentence("If students can't connect, allow port 8080."));
        assertEquals("No fix part.", HostPanel.firstSentence("No fix part."));
    }
}
