package iot.gateway;


import iot.messaging.JmsSupport;
import iot.messaging.JmsTopics;
import iot.model.SensorReading;
import javax.jms.Connection;
import javax.jms.MessageProducer;
import javax.jms.Session;
import javax.jms.Topic;
import javax.jms.TextMessage;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;

public class Gateway {
    public static void main(String[] args) throws Exception {
        int udpPort = args.length > 0 ? Integer.parseInt(args[0]) : 5000;
        Connection connection = JmsSupport.openConnection();
        try (DatagramSocket udp = new DatagramSocket(udpPort)) {
            Session session = JmsSupport.newSession(connection);
            Topic topic = session.createTopic(JmsTopics.SENSOR_TOPIC);
            MessageProducer producer = session.createProducer(topic);
            System.out.println("Gateway prête: écoute UDP " + udpPort + " et publie vers JMS " + JmsTopics.SENSOR_TOPIC);
            byte[] buffer = new byte[1024];
            while (true) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                udp.receive(packet);
                String raw = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8);
                try {
                    SensorReading reading = SensorReading.fromWire(raw);
                    TextMessage msg = session.createTextMessage(reading.toWire());
                    msg.setStringProperty("sensorId", reading.sensorId());
                    msg.setDoubleProperty("temperature", reading.temperature());
                    msg.setDoubleProperty("humidity", reading.humidity());
                    producer.send(msg);
                    System.out.println("Trame valide " + reading.toWire() + " -> message JMS publié");
                } catch (Exception invalid) {
                    System.err.println("Trame rejetée: " + raw + " | Motif: " + invalid.getMessage());
                }
            }
        } finally {
            connection.close();
        }
    }
}
