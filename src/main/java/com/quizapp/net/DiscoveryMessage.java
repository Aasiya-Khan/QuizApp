package com.quizapp.net;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.Pattern;

// S8: the small "here I am" message the host sends to the whole local network every 2 seconds, as UDP:
//   {"app":"QuizApp","className":"Class 10B","ip":"10.69.126.103","port":8080}
// Anyone on the network can send UDP packets, so a received message is checked carefully before it is shown.
public record DiscoveryMessage(String app, String className, String ip, int port) {

    // Not shown to anyone. It stays "QuizApp" after the rename to LANtern, so older and newer apps still find each other.
    public static final String APP = "QuizApp";
    public static final int UDP_PORT = 8081;          // the "notice board" port the joining apps listen on
    public static final int MAX_BYTES = 512;          // a real message is ~100 bytes; anything bigger is ignored
    public static final int MAX_NAME = 60;

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern IPV4 = Pattern.compile("(25[0-5]|2[0-4]\\d|1?\\d?\\d)(\\.(25[0-5]|2[0-4]\\d|1?\\d?\\d)){3}");

    public static DiscoveryMessage of(String className, String ip, int port) {
        return new DiscoveryMessage(APP, cleanName(className), ip, port);
    }

    public byte[] toBytes() {
        try {
            return JSON.writeValueAsBytes(this);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // Empty if the packet isn't a valid QuizApp announcement (wrong app, bad IP or port, too big, not JSON).
    public static Optional<DiscoveryMessage> parse(byte[] data, int length) {
        if (length <= 0 || length > MAX_BYTES) {
            return Optional.empty();
        }
        try {
            JsonNode n = JSON.readTree(new String(data, 0, length, StandardCharsets.UTF_8));
            if (n == null || !APP.equals(n.path("app").asText()) || !n.path("port").isInt()) {
                return Optional.empty();
            }
            String ip = n.path("ip").asText("");
            int port = n.path("port").asInt();
            if (!IPV4.matcher(ip).matches() || port < 1 || port > 65535) {
                return Optional.empty();
            }
            return Optional.of(of(n.path("className").asText(""), ip, port));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    // What the student types in the Server IP box: "10.69.126.103", or "10.69.126.103:9090" for another port.
    public String serverAddress() {
        return port == 8080 ? ip : ip + ":" + port;
    }

    // No control characters (a line break could fake a second line in the list), not empty, not too long.
    static String cleanName(String name) {
        String clean = name == null ? "" : name.replaceAll("\\p{Cntrl}", " ").trim();
        if (clean.isEmpty()) {
            clean = "LANtern class";
        }
        return clean.length() > MAX_NAME ? clean.substring(0, MAX_NAME) : clean;
    }
}
