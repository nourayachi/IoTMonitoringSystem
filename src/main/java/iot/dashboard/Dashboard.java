package iot.dashboard;

import iot.alerts.AlertRules;
import iot.messaging.JmsSupport;
import iot.messaging.JmsTopics;
import iot.model.Alert;
import iot.model.SensorReading;
import javax.jms.Connection;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.Session;
import javax.jms.TextMessage;
import javax.jms.Topic;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Dashboard console. Argument optionnel "clear" : efface l'écran à chaque rafraîchissement (terminal ANSI). */
public class Dashboard {
    private static final int MAX_ALERTS = 5;
    private static final Map<String, SensorReading> latest = new TreeMap<>();
    private static final Deque<String> recentAlerts = new ArrayDeque<>();
    private static boolean clear;

    public static void main(String[] args) throws Exception {
        clear = args.length > 0 && args[0].equalsIgnoreCase("clear");
        Connection connection = JmsSupport.openConnection();
        try {
            Session session = JmsSupport.newSession(connection);
            Topic sensorTopic = session.createTopic(JmsTopics.SENSOR_TOPIC);
            Topic alertTopic = session.createTopic(JmsTopics.ALERT_TOPIC);
            MessageConsumer sensorConsumer = session.createConsumer(sensorTopic);
            MessageConsumer alertConsumer = session.createConsumer(alertTopic);
            sensorConsumer.setMessageListener(m -> onMessage(m, true));
            alertConsumer.setMessageListener(m -> onMessage(m, false));
            System.out.println("Dashboard console connecté. En attente de mesures... (Ctrl+C pour arrêter)");
            Thread.currentThread().join();
        } finally {
            connection.close();
        }
    }

    private static synchronized void onMessage(Message m, boolean isReading) {
        try {
            if (!(m instanceof TextMessage text)) return;
            if (isReading) {
                SensorReading r = SensorReading.fromWire(text.getText());
                latest.put(r.sensorId(), r);
            } else {
                Alert a = Alert.fromWire(text.getText());
                recentAlerts.addFirst(String.format(Locale.ROOT, "%s | %s | T=%.1f | H=%.1f",
                        a.sensorId(), a.kind(), a.temperature(), a.humidity()));
                while (recentAlerts.size() > MAX_ALERTS) recentAlerts.removeLast();
            }
            render();
        } catch (Exception e) {
            System.err.println("Dashboard: message ignoré (" + e.getMessage() + ")");
        }
    }

    private static void render() {
        StringBuilder sb = new StringBuilder();
        if (clear) sb.append("\033[H\033[2J");
        sb.append("\n========== IoT DASHBOARD ==========\n\n");
        for (SensorReading r : latest.values()) {
            sb.append(String.format(Locale.ROOT, "%-4s | Température : %5.1f | Humidité : %5.1f | %s%n",
                    r.sensorId(), r.temperature(), r.humidity(), AlertRules.state(r)));
        }
        sb.append("\n--- Dernières alertes ---\n");
        if (recentAlerts.isEmpty()) sb.append("(aucune)\n");
        for (String a : recentAlerts) sb.append(a).append('\n');
        sb.append("\n===================================\n");
        System.out.print(sb);
    }
}
