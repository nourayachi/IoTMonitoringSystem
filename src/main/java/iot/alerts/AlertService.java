package iot.alerts;

import iot.messaging.JmsSupport;
import iot.messaging.JmsTopics;
import iot.model.Alert;
import iot.model.SensorReading;
import iot.model.Subsystem;
import javax.jms.Connection;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.MessageProducer;
import javax.jms.Session;
import javax.jms.TextMessage;
import javax.jms.Topic;
import java.util.List;
import java.util.Locale;

public class AlertService {
    public static void main(String[] args) throws Exception {
        Connection connection = JmsSupport.openConnection();
        try {
            Session session = JmsSupport.newSession(connection);
            Topic readingsTopic = session.createTopic(JmsTopics.SENSOR_TOPIC);
            Topic alertsTopic = session.createTopic(JmsTopics.ALERT_TOPIC);
            Topic interventionTopic = session.createTopic(JmsTopics.INTERVENTION_TOPIC);
            MessageConsumer consumer = session.createConsumer(readingsTopic);
            MessageProducer alertProducer = session.createProducer(alertsTopic);
            MessageProducer interventionProducer = session.createProducer(interventionTopic);
            System.out.println("AlertService actif. Seuils: température > " + AlertRules.TEMP_CRITICAL
                    + "°C, humidité > " + AlertRules.HUMIDITY_CRITICAL + "%, risque incendie > "
                    + AlertRules.TEMP_FIRE_RISK + "°C");
            while (true) {
                Message message = consumer.receive();
                if (!(message instanceof TextMessage text)) {
                    System.err.println("Message ignoré (pas un TextMessage): " + message);
                    continue;
                }
                SensorReading r;
                try {
                    r = SensorReading.fromWire(text.getText());
                } catch (RuntimeException invalid) {
                    System.err.println("Mesure invalide ignorée: " + text.getText() + " | " + invalid.getMessage());
                    continue;
                }
                if (!AlertRules.isCritical(r)) {
                    System.out.println(String.format(Locale.ROOT, "NORMAL: %s | T=%.1f°C | H=%.1f%%",
                            r.sensorId(), r.temperature(), r.humidity()));
                    continue;
                }
                Alert alert = new Alert(r.sensorId(), AlertRules.kind(r), r.temperature(), r.humidity(), r.timestamp());
                TextMessage alertMsg = session.createTextMessage(alert.toWire());
                alertMsg.setStringProperty("sensorId", r.sensorId());
                alertProducer.send(alertMsg);

                List<Subsystem> targets = AlertRules.route(r);
                for (Subsystem target : targets) {
                    TextMessage interventionMsg = session.createTextMessage(alert.toWire());
                    interventionMsg.setStringProperty("targetSubsystem", target.name());
                    interventionProducer.send(interventionMsg);
                }
                System.out.println("ALERTE publiée: " + alert.toWire() + " -> routée vers " + targets);
            }
        } finally {
            connection.close();
        }
    }
}
