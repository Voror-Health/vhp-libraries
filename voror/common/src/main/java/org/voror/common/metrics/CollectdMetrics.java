package org.voror.common.metrics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;

public class CollectdMetrics {

    private static final Logger log = LoggerFactory.getLogger(CollectdMetrics.class);

    private final String host;
    private final int port;
    private final String socketPath;
    private final boolean useUnixSocket;
    private DatagramSocket udpSocket;

    public CollectdMetrics(String host, int port) {
        this.host = host;
        this.port = port;
        this.socketPath = null;
        this.useUnixSocket = false;
        try {
            this.udpSocket = new DatagramSocket();
            this.udpSocket.setBroadcast(true);
        } catch (SocketException e) {
            log.error("Failed to create UDP socket for collectd", e);
        }
    }

    public CollectdMetrics(String socketPath) {
        this.host = null;
        this.port = 0;
        this.socketPath = socketPath;
        this.useUnixSocket = true;
    }

    public void send(String name, double value, MetricType type) {
        String typeStr = type == MetricType.COUNTER ? "counter" : "gauge";
        String payload = String.format("%s-%s:%.6f:%s\n", name, typeStr.toLowerCase(), value, typeStr.toLowerCase());

        try {
            if (useUnixSocket) {
                try (var os = new FileOutputStream(socketPath)) {
                    os.write(payload.getBytes());
                }
            } else if (udpSocket != null) {
                var packet = new DatagramPacket(
                        payload.getBytes(), payload.length(),
                        InetAddress.getByName(host), port);
                udpSocket.send(packet);
            }
        } catch (Exception e) {
            log.warn("Failed to send metric to collectd: {}", name, e);
        }
    }

    public void close() {
        if (udpSocket != null && !udpSocket.isClosed()) {
            udpSocket.close();
        }
    }
}
