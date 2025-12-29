package network;

import me.ippolitov.fit.snakes.SnakesProto.GameMessage;
import java.io.IOException;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Enumeration;

public class UnicastSocketHandler {
    private DatagramSocket socket;
    private int localPort;
    private static final String MULTICAST_ADDRESS = "239.192.0.4";
    private static final int MULTICAST_PORT = 9192;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("HH:mm:ss.SSS");

    public void initialize() throws IOException {
        socket = new DatagramSocket();
        socket.setSoTimeout(10);
        localPort = socket.getLocalPort();
        setupMulticastOptions();

        String timestamp = dateFormat.format(new Date());
        System.out.println("[" + timestamp + "] [DEBUG] [" +
                Thread.currentThread().getName() + "(" + Thread.currentThread().getId() +
                ")] [UnicastSocketHandler] Socket bound to port: " + localPort);
    }

    private void setupMulticastOptions() throws IOException {
        socket.setReuseAddress(true);
        try {
            NetworkInterface networkInterface = getDefaultNetworkInterface();
            if (networkInterface != null) {
                socket.setOption(StandardSocketOptions.IP_MULTICAST_IF, networkInterface);
                System.out.println("[UnicastSocketHandler] Using network interface: " + networkInterface.getName());
            }
        } catch (Exception e) {
            System.err.println("[UnicastSocketHandler] Warning: Could not set multicast interface: " + e.getMessage());
        }
    }

    private NetworkInterface getDefaultNetworkInterface() throws SocketException {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces.hasMoreElements()) {
            NetworkInterface ni = interfaces.nextElement();
            if (ni.isUp() && !ni.isLoopback() && ni.supportsMulticast()) {
                return ni;
            }
        }
        return null;
    }

    public void sendUnicastMessage(GameMessage message, InetAddress address, int port) throws IOException {
        byte[] data = message.toByteArray();
        DatagramPacket packet = new DatagramPacket(data, data.length, address, port);

        String timestamp = dateFormat.format(new Date());
        System.out.println("[" + timestamp + "] [DEBUG] [" +
                Thread.currentThread().getName() + "(" + Thread.currentThread().getId() +
                ")] [UnicastSocketHandler] Sending UNICAST " + getMessageType(message) +
                " from port: " + localPort +
                " to " + address.getHostAddress() + ":" + port +
                " (seq=" + message.getMsgSeq() + ", size=" + data.length + " bytes)");

        socket.send(packet);
    }

    public void sendMulticastMessage(GameMessage message) throws IOException {
        InetAddress group = InetAddress.getByName(MULTICAST_ADDRESS);
        byte[] data = message.toByteArray();
        DatagramPacket packet = new DatagramPacket(data, data.length, group, MULTICAST_PORT);

        String timestamp = dateFormat.format(new Date());
        System.out.println("[" + timestamp + "] [DEBUG] [" +
                Thread.currentThread().getName() + "(" + Thread.currentThread().getId() +
                ")] [UnicastSocketHandler] Sending MULTICAST " + getMessageType(message) +
                " from port: " + localPort +
                " to " + MULTICAST_ADDRESS + ":" + MULTICAST_PORT +
                " (seq=" + message.getMsgSeq() + ", size=" + data.length + " bytes)");

        socket.send(packet);
    }

    public DatagramPacket receivePacket() throws IOException {
        byte[] buffer = new byte[65535];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

        try {
            socket.receive(packet);

            String timestamp = dateFormat.format(new Date());
            System.out.println("[" + timestamp + "] [DEBUG] [" +
                    Thread.currentThread().getName() + "(" + Thread.currentThread().getId() +
                    ")] [UnicastSocketHandler] Received " + packet.getLength() +
                    " bytes from " + packet.getAddress().getHostAddress() +
                    ":" + packet.getPort());

            return packet;
        } catch (SocketTimeoutException e) {
            return null;
        }
    }

    public GameMessage parsePacket(DatagramPacket packet) throws IOException {
        if (packet == null) return null;

        try {
            GameMessage message = GameMessage.parseFrom(
                    Arrays.copyOf(packet.getData(), packet.getLength()));

            String timestamp = dateFormat.format(new Date());
            System.out.println("[" + timestamp + "] [DEBUG] [" +
                    Thread.currentThread().getName() + "(" + Thread.currentThread().getId() +
                    ")] [UnicastSocketHandler] Parsed " + getMessageType(message) +
                    ", seq=" + message.getMsgSeq());

            return message;
        } catch (Exception e) {
            String timestamp = dateFormat.format(new Date());
            System.err.println("[" + timestamp + "] [ERROR] [" +
                    Thread.currentThread().getName() + "(" + Thread.currentThread().getId() +
                    ")] [UnicastSocketHandler] Failed to parse packet: " + e.getMessage());
            return null;
        }
    }

    private String getMessageType(GameMessage message) {
        if (message.hasPing()) return "PingMsg";
        if (message.hasSteer()) return "SteerMsg";
        if (message.hasAck()) return "AckMsg";
        if (message.hasState()) return "StateMsg";
        if (message.hasAnnouncement()) return "AnnouncementMsg";
        if (message.hasJoin()) return "JoinMsg";
        if (message.hasError()) return "ErrorMsg";
        if (message.hasRoleChange()) return "RoleChangeMsg";
        if (message.hasDiscover()) return "DiscoverMsg";
        return "Unknown";
    }

    public int getLocalPort() {
        return localPort;
    }

    public void close() {
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }
}