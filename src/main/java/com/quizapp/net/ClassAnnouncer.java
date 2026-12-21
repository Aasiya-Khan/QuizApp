package com.quizapp.net;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

// S8 host side: every 2 seconds, on every network of this computer (Wi-Fi, hotspot), shout
// {"app":"QuizApp","className":...,"ip":<my IP on THAT network>,"port":8080} to the network's broadcast address.
// Like a lighthouse: it doesn't know who is listening, it just keeps flashing.
public class ClassAnnouncer {

    public static final long EVERY_MS = 2000;

    private final int serverPort;
    private final List<InetSocketAddress> fixedTargets;   // tests: send to 127.0.0.1:<port> instead of broadcasting
    private volatile String className;
    private ScheduledExecutorService timer;
    private DatagramSocket socket;

    public ClassAnnouncer(String className, int serverPort) {
        this(className, serverPort, null);
    }

    ClassAnnouncer(String className, int serverPort, List<InetSocketAddress> fixedTargets) {
        this.className = className;
        this.serverPort = serverPort;
        this.fixedTargets = fixedTargets;
    }

    public void setClassName(String name) {
        className = name;
    }

    public void start() throws SocketException {
        socket = new DatagramSocket();
        socket.setBroadcast(true);   // allowed to send to x.x.x.255
        timer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "class-announcer");
            t.setDaemon(true);       // don't keep the app alive just for this
            return t;
        });
        timer.scheduleAtFixedRate(this::announceOnce, 0, EVERY_MS, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        if (timer != null) {
            timer.shutdownNow();
        }
        if (socket != null) {
            socket.close();
        }
    }

    void announceOnce() {
        for (Target t : targets()) {
            byte[] data = DiscoveryMessage.of(className, t.myIp, serverPort).toBytes();
            try {
                socket.send(new DatagramPacket(data, data.length, t.to));
            } catch (IOException e) {
                // a network went away (hotspot off): try again in 2 seconds
            }
        }
    }

    private record Target(String myIp, InetSocketAddress to) { }

    // One target per network: the broadcast address of that network (e.g. 10.69.126.255) and this computer's IP there.
    private List<Target> targets() {
        List<Target> result = new ArrayList<>();
        if (fixedTargets != null) {
            for (InetSocketAddress a : fixedTargets) {
                result.add(new Target("127.0.0.1", a));
            }
            return result;
        }
        try {
            for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nic.isUp() || nic.isLoopback()) {
                    continue;
                }
                for (InterfaceAddress a : nic.getInterfaceAddresses()) {
                    InetAddress broadcast = a.getBroadcast();
                    if (a.getAddress() instanceof Inet4Address && broadcast != null
                            && !a.getAddress().getHostAddress().startsWith("169.254.")) {
                        result.add(new Target(a.getAddress().getHostAddress(),
                                new InetSocketAddress(broadcast, DiscoveryMessage.UDP_PORT)));
                    }
                }
            }
        } catch (SocketException e) {
            // no network information this time
        }
        return result;
    }
}
