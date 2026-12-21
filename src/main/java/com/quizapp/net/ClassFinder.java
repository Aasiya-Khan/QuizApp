package com.quizapp.net;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// S8 student side: listens on UDP port 8081 for hosts' announcements and keeps the list of classes heard recently.
// A class that hasn't been heard for 6 seconds (3 missed announcements) disappears from the list.
public class ClassFinder {

    public static final long FORGET_AFTER_MS = 6000;

    private final int port;
    private final long forgetAfterMs;
    private final Map<String, Heard> heard = new ConcurrentHashMap<>();   // key: ip:port
    private volatile DatagramSocket socket;
    private Thread thread;

    private record Heard(DiscoveryMessage message, long atMs) { }

    public ClassFinder() {
        this(DiscoveryMessage.UDP_PORT, FORGET_AFTER_MS);
    }

    ClassFinder(int port, long forgetAfterMs) {
        this.port = port;
        this.forgetAfterMs = forgetAfterMs;
    }

    // Throws if the port can't be opened; the Join screen then says "enter the IP manually".
    public synchronized void start() throws SocketException {
        if (socket != null) {
            return;
        }
        DatagramSocket s = new DatagramSocket(null);
        s.setReuseAddress(true);    // two QuizApps on one computer may both listen
        s.bind(new InetSocketAddress(port));
        s.setSoTimeout(500);        // wake up twice a second, so stop() is quick
        socket = s;
        thread = new Thread(this::listen, "class-finder");
        thread.setDaemon(true);
        thread.start();
    }

    public synchronized void stop() {
        if (socket != null) {
            socket.close();
            socket = null;
        }
        heard.clear();
    }

    private void listen() {
        byte[] buffer = new byte[DiscoveryMessage.MAX_BYTES + 1];   // +1: so a too-big packet is noticed
        DatagramSocket s = socket;
        while (s != null && !s.isClosed()) {
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            try {
                s.receive(packet);
                DiscoveryMessage.parse(packet.getData(), packet.getLength()).ifPresent(m ->
                        heard.put(m.ip() + ":" + m.port(), new Heard(m, System.currentTimeMillis())));
            } catch (SocketTimeoutException e) {
                // nothing this half second
            } catch (IOException e) {
                return;   // socket closed by stop()
            }
        }
    }

    // The UDP port really listened on (tests start with port 0 = "any free port").
    int port() {
        return socket.getLocalPort();
    }

    // The classes heard in the last 6 seconds, sorted by name.
    public List<DiscoveryMessage> classes() {
        long now = System.currentTimeMillis();
        heard.values().removeIf(h -> now - h.atMs() > forgetAfterMs);
        List<DiscoveryMessage> list = new ArrayList<>();
        for (Heard h : heard.values()) {
            list.add(h.message());
        }
        list.sort(Comparator.comparing(DiscoveryMessage::className, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(DiscoveryMessage::ip));
        return list;
    }
}
