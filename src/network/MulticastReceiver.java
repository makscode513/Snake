package network;

import me.ippolitov.fit.snakes.SnakesProto;
import java.io.IOException;
import java.net.*;
import java.util.Arrays;
import java.text.SimpleDateFormat;
import java.util.Date;

public class MulticastReceiver {
    private MulticastSocket receiveSocket; // Только для приема
    private static final String MULTICAST_ADDRESS = "239.192.0.4";
    private static final int MULTICAST_PORT = 9192;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("HH:mm:ss.SSS");

    public void initialize() throws IOException {
        receiveSocket = new MulticastSocket(MULTICAST_PORT);
        receiveSocket.setReuseAddress(true);
        InetAddress group = InetAddress.getByName(MULTICAST_ADDRESS);
        receiveSocket.joinGroup(group);
        receiveSocket.setSoTimeout(100);

        String timestamp = dateFormat.format(new Date());
        System.out.println("[" + timestamp + "] [DEBUG] [" +
                Thread.currentThread().getName() + "(" + Thread.currentThread().getId() +
                ")] [MulticastReceiver] Listening on " + MULTICAST_ADDRESS +
                ":" + MULTICAST_PORT);
    }

    public DatagramPacket receivePacket() throws IOException {
        byte[] buffer = new byte[65535];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

        try {
            receiveSocket.receive(packet);

            String timestamp = dateFormat.format(new Date());
            System.out.println("[" + timestamp + "] [DEBUG] [" +
                    Thread.currentThread().getName() + "(" + Thread.currentThread().getId() +
                    ")] [MulticastReceiver] Received " + packet.getLength() +
                    " bytes from " + packet.getAddress().getHostAddress() +
                    ":" + packet.getPort());

            return packet;
        } catch (SocketTimeoutException e) {
            return null;
        }
    }

    public SnakesProto.GameMessage parsePacket(DatagramPacket packet) {
        if (packet == null) return null;

        try {
            return SnakesProto.GameMessage.parseFrom(
                    Arrays.copyOf(packet.getData(), packet.getLength()));
        } catch (Exception e) {
            String timestamp = dateFormat.format(new Date());
            System.err.println("[" + timestamp + "] [ERROR] [" +
                    Thread.currentThread().getName() + "(" + Thread.currentThread().getId() +
                    ")] [MulticastReceiver] Parse error: " + e.getMessage());
            return null;
        }
    }

    public void close() {
        if (receiveSocket != null && !receiveSocket.isClosed()) {
            try {
                InetAddress group = InetAddress.getByName(MULTICAST_ADDRESS);
                receiveSocket.leaveGroup(group);
            } catch (IOException e) {
                System.err.println("[Network] Error leaving multicast group: " + e.getMessage());
            }
            receiveSocket.close();
        }
    }
}