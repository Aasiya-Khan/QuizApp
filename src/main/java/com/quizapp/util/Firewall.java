package com.quizapp.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

// A hint for the host screen if a firewall may block students from reaching port 8080.
// macOS: we ask the built-in firewall whether it is on (no admin password needed) and only show the hint then.
// Windows: we can't ask without admin rights, so the hint is always shown.
public final class Firewall {

    private Firewall() { }

    // The hint to show, or null if no hint is needed.
    public static String hint() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("mac")) {
            return macFirewallOn()
                    ? "The Mac firewall is on. If macOS asks \"Accept incoming network connections?\", click Allow. "
                      + "If students can't connect: System Preferences → Security & Privacy → Firewall → Firewall Options "
                      + "(macOS 13+: System Settings → Network → Firewall → Options) → QuizApp → Allow incoming connections."
                    : null;
        }
        if (os.contains("win")) {
            return "If Windows asks about QuizApp, tick \"Private networks\" and click Allow. "
                    + "If students can't connect: Windows Security → Firewall → Allow an app → QuizApp (Private).";
        }
        return "If students can't connect, allow incoming TCP port 8080 in this computer's firewall.";
    }

    // Runs: /usr/libexec/ApplicationFirewall/socketfilterfw --getglobalstate  ->  "Firewall is enabled. (State = 1)"
    // If the check itself fails, we say "on", so the hint is shown rather than hidden.
    private static boolean macFirewallOn() {
        try {
            Process p = new ProcessBuilder("/usr/libexec/ApplicationFirewall/socketfilterfw", "--getglobalstate")
                    .redirectErrorStream(true).start();
            if (!p.waitFor(3, TimeUnit.SECONDS)) {
                p.destroy();
                return true;
            }
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).toLowerCase();
            return !out.contains("disabled");
        } catch (IOException e) {
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return true;
        }
    }
}
