package com.quizapp.net;

import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// S8: the broadcast message (encode / decode / reject) and a real UDP round trip on this computer.
class DiscoveryTest {

    private static java.util.Optional<DiscoveryMessage> parse(String json) {
        byte[] b = json.getBytes(StandardCharsets.UTF_8);
        return DiscoveryMessage.parse(b, b.length);
    }

    @Test
    void encodeThenDecodeGivesTheSameMessage() {
        DiscoveryMessage m = DiscoveryMessage.of("Class 10B", "10.69.126.103", 8080);
        byte[] bytes = m.toBytes();
        assertEquals("{\"app\":\"QuizApp\",\"className\":\"Class 10B\",\"ip\":\"10.69.126.103\",\"port\":8080}",
                new String(bytes, StandardCharsets.UTF_8));
        assertEquals(m, DiscoveryMessage.parse(bytes, bytes.length).orElseThrow());
        assertEquals("10.69.126.103", m.serverAddress());
        assertEquals("10.0.0.5:9090", DiscoveryMessage.of("X", "10.0.0.5", 9090).serverAddress());
    }

    @Test
    void packetsThatAreNotAValidQuizAppAnnouncementAreIgnored() {
        assertTrue(parse("{\"app\":\"OtherApp\",\"className\":\"X\",\"ip\":\"10.0.0.5\",\"port\":8080}").isEmpty());
        assertTrue(parse("{\"app\":\"QuizApp\",\"className\":\"X\",\"ip\":\"evil.example.com\",\"port\":8080}").isEmpty());
        assertTrue(parse("{\"app\":\"QuizApp\",\"className\":\"X\",\"ip\":\"10.0.0.256\",\"port\":8080}").isEmpty());
        assertTrue(parse("{\"app\":\"QuizApp\",\"className\":\"X\",\"ip\":\"10.0.0.5\",\"port\":70000}").isEmpty());
        assertTrue(parse("{\"app\":\"QuizApp\",\"className\":\"X\",\"ip\":\"10.0.0.5\",\"port\":\"8080\"}").isEmpty());
        assertTrue(parse("not json at all").isEmpty());
        assertTrue(parse("{\"app\":\"QuizApp\",\"className\":\"" + "x".repeat(600) + "\",\"ip\":\"10.0.0.5\",\"port\":8080}")
                .isEmpty(), "too big");
    }

    @Test
    void classNamesAreCleanedUp() {
        assertEquals("Class 10B fake line", parse("{\"app\":\"QuizApp\",\"className\":\"Class 10B\\nfake line\","
                + "\"ip\":\"10.0.0.5\",\"port\":8080}").orElseThrow().className());
        assertEquals("LANtern class", DiscoveryMessage.of("  ", "10.0.0.5", 8080).className());
        assertEquals(DiscoveryMessage.MAX_NAME, DiscoveryMessage.of("y".repeat(100), "10.0.0.5", 8080).className().length());
    }

    @Test
    void theFinderHearsTheAnnouncerAndForgetsItWhenItStops() throws Exception {
        ClassFinder finder = new ClassFinder(0, 1500);   // any free port; forget after 1.5 s
        finder.start();
        ClassAnnouncer announcer = new ClassAnnouncer("Class 10B", 8080,
                List.of(new InetSocketAddress("127.0.0.1", finder.port())));
        try {
            announcer.start();
            List<DiscoveryMessage> heard = waitFor(finder, 1);
            assertEquals("Class 10B", heard.get(0).className());
            assertEquals("127.0.0.1", heard.get(0).ip());

            announcer.setClassName("Class 10B (Java)");   // renamed while hosting: the list follows
            Thread.sleep(ClassAnnouncer.EVERY_MS + 500);
            assertEquals("Class 10B (Java)", finder.classes().get(0).className());

            announcer.stop();                              // hosting stopped: the class disappears
            Thread.sleep(2000);
            assertTrue(finder.classes().isEmpty());
        } finally {
            announcer.stop();
            finder.stop();
        }
    }

    private static List<DiscoveryMessage> waitFor(ClassFinder finder, int count) throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            List<DiscoveryMessage> list = finder.classes();
            if (list.size() >= count) {
                return list;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("nothing heard");
    }
}
