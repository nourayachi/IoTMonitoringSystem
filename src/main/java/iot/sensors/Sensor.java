package iot.sensors;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import iot.model.SensorReading;

public class Sensor {
    public static void main(String[] args) throws Exception {
        String id = args.length > 0 ? args[0] : "S1";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 5000;
        int intervalSeconds = args.length > 2 ? Integer.parseInt(args[2]) : 10;
        Random random = new Random();
        InetAddress gateway = InetAddress.getByName("127.0.0.1");
        try (DatagramSocket socket = new DatagramSocket()) {
            System.out.println("Sensor " + id + " actif - UDP vers localhost:" + port + " (Ctrl+C pour arrêter)");
            while (true) {
                // Random data with occasional high temperature or humidity for alert demos
                double temperature = 18 + random.nextDouble() * 35;
                double humidity = 25 + random.nextDouble() * 70;
                if (random.nextInt(8) == 0) temperature = 42 + random.nextDouble() * 15;
                if (random.nextInt(10) == 0) humidity = 82 + random.nextDouble() * 15;
                SensorReading reading = new SensorReading(id, Math.round(temperature * 10) / 10.0,
                        Math.round(humidity * 10) / 10.0, System.currentTimeMillis());
                byte[] bytes = reading.toWire().getBytes(StandardCharsets.UTF_8);
                socket.send(new DatagramPacket(bytes, bytes.length, gateway, port));
                System.out.printf(java.util.Locale.ROOT, "[%s] envoyé: T=%.1f°C, H=%.1f%%\n", id, reading.temperature(), reading.humidity());
                Thread.sleep(intervalSeconds * 1000L);
            }
        }
    }
}
