package iot.intervention;

import iot.messaging.JmsSupport;
import iot.messaging.JmsTopics;
import iot.model.Alert;
import iot.model.Subsystem;
import javax.jms.Connection;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.Session;
import javax.jms.TextMessage;
import javax.jms.Topic;

/**
 * Sous-système d'intervention simulé.
 * Usage: InterventionService [COOLING|MAINTENANCE|SECURITY|ALL]   (défaut: ALL)
 * Chaque instance ne reçoit que les alertes de son sous-système (sélecteur JMS sur targetSubsystem).
 */
public class InterventionService {
    public static void main(String[] args) throws Exception {
        String arg = args.length > 0 ? args[0].trim().toUpperCase() : "ALL";
        Subsystem only = arg.equals("ALL") ? null : Subsystem.valueOf(arg);
        String label = only == null ? "TOUS" : only.label();
        Connection connection = JmsSupport.openConnection();
        try {
            Session session = JmsSupport.newSession(connection);
            Topic topic = session.createTopic(JmsTopics.INTERVENTION_TOPIC);
            MessageConsumer consumer = only == null
                    ? session.createConsumer(topic)
                    : session.createConsumer(topic, "targetSubsystem = '" + only.name() + "'");
            System.out.println("Service Intervention [" + label + "] prêt - écoute " + JmsTopics.INTERVENTION_TOPIC);
            while (true) {
                Message message = consumer.receive();
                if (!(message instanceof TextMessage text)) continue;
                try {
                    Alert a = Alert.fromWire(text.getText());
                    Subsystem target = Subsystem.valueOf(text.getStringProperty("targetSubsystem"));
                    System.out.println("\n*** Alerte critique reçue ***"
                            + "\nCapteur : " + a.sensorId()
                            + "\nType : " + a.kind() + " (T=" + a.temperature() + " °C, H=" + a.humidity() + " %)"
                            + "\nSous-système : " + target.label()
                            + "\nIntervention demandée\n");
                } catch (RuntimeException invalid) {
                    System.err.println("Message d'intervention invalide: " + text.getText() + " | " + invalid.getMessage());
                }
            }
        } finally {
            connection.close();
        }
    }
}
