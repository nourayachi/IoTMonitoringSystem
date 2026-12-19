package iot.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import iot.alerts.AlertRules;
import iot.messaging.JmsSupport;
import iot.messaging.JmsTopics;
import iot.model.Alert;
import iot.model.SensorReading;
import iot.model.Subsystem;
import javax.jms.Connection;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.Session;
import javax.jms.TextMessage;
import javax.jms.Topic;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Plateforme web : s'abonne aux 3 topics JMS et sert une page de supervision en temps réel.
 * Usage: WebServer [port]   (défaut 8080) puis ouvrir http://localhost:8080
 *   GET /           -> la page
 *   GET /events     -> flux Server-Sent Events (état complet à chaque changement)
 *   GET /api/state  -> état courant en JSON
 */
public class WebServer {
    private static final int HISTORY = 40;
    private static final int MAX_EVENTS = 50;

    private record Intervention(Alert alert, Subsystem subsystem) {}

    private static final class SensorState {
        SensorReading last;
        long receivedAt;
        final Deque<SensorReading> history = new ArrayDeque<>();
    }

    private static final Object LOCK = new Object();
    private static final Map<String, SensorState> sensors = new TreeMap<>();
    private static final Deque<Alert> alerts = new ArrayDeque<>();
    private static final Deque<Intervention> interventions = new ArrayDeque<>();
    private static long readingCount, alertCount, interventionCount;
    private static final List<OutputStream> clients = new CopyOnWriteArrayList<>();

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        byte[] page = loadPage();

        Connection connection = JmsSupport.openConnection();
        try {
            Session session = JmsSupport.newSession(connection);
            subscribe(session, JmsTopics.SENSOR_TOPIC, WebServer::onReading);
            subscribe(session, JmsTopics.ALERT_TOPIC, WebServer::onAlert);
            subscribe(session, JmsTopics.INTERVENTION_TOPIC, WebServer::onIntervention);

            HttpServer http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
            http.createContext("/", ex -> {
                if (!ex.getRequestURI().getPath().equals("/")) { send(ex, 404, "text/plain; charset=utf-8", "Not found".getBytes(StandardCharsets.UTF_8)); return; }
                send(ex, 200, "text/html; charset=utf-8", page);
            });
            http.createContext("/api/state", ex ->
                    send(ex, 200, "application/json; charset=utf-8", stateJson().getBytes(StandardCharsets.UTF_8)));
            http.createContext("/events", WebServer::events);
            http.setExecutor(Executors.newCachedThreadPool());
            http.start();
            System.out.println("Plateforme web prête: http://localhost:" + port + "  (Ctrl+C pour arrêter)");
            Thread.currentThread().join();
        } finally {
            connection.close();
        }
    }

    private interface Handler { void handle(TextMessage m) throws Exception; }

    private static void subscribe(Session session, String name, Handler handler) throws Exception {
        Topic topic = session.createTopic(name);
        MessageConsumer consumer = session.createConsumer(topic);
        consumer.setMessageListener((Message m) -> {
            try {
                if (m instanceof TextMessage text) handler.handle(text);
            } catch (Exception e) {
                System.err.println("Web: message ignoré sur " + name + " (" + e.getMessage() + ")");
            }
        });
    }

    private static void onReading(TextMessage m) throws Exception {
        SensorReading r = SensorReading.fromWire(m.getText());
        synchronized (LOCK) {
            SensorState s = sensors.computeIfAbsent(r.sensorId(), k -> new SensorState());
            s.last = r;
            s.receivedAt = System.currentTimeMillis();
            s.history.addLast(r);
            while (s.history.size() > HISTORY) s.history.removeFirst();
            readingCount++;
        }
        broadcast();
    }

    private static void onAlert(TextMessage m) throws Exception {
        Alert a = Alert.fromWire(m.getText());
        synchronized (LOCK) {
            alerts.addFirst(a);
            while (alerts.size() > MAX_EVENTS) alerts.removeLast();
            alertCount++;
        }
        broadcast();
    }

    private static void onIntervention(TextMessage m) throws Exception {
        Alert a = Alert.fromWire(m.getText());
        Subsystem s = Subsystem.valueOf(m.getStringProperty("targetSubsystem"));
        synchronized (LOCK) {
            interventions.addFirst(new Intervention(a, s));
            while (interventions.size() > MAX_EVENTS) interventions.removeLast();
            interventionCount++;
        }
        broadcast();
    }

    // ---------- JSON ----------
    private static String q(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> { if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c); }
            }
        }
        return sb.append('"').toString();
    }

    private static String num(double d) { return String.format(Locale.ROOT, "%.1f", d); }

    private static String stateJson() {
        synchronized (LOCK) {
            StringBuilder sb = new StringBuilder();
            sb.append("{\"now\":").append(System.currentTimeMillis())
              .append(",\"counts\":{\"readings\":").append(readingCount)
              .append(",\"alerts\":").append(alertCount)
              .append(",\"interventions\":").append(interventionCount).append('}')
              .append(",\"thresholds\":{\"temp\":").append(AlertRules.TEMP_CRITICAL)
              .append(",\"humidity\":").append(AlertRules.HUMIDITY_CRITICAL)
              .append(",\"fire\":").append(AlertRules.TEMP_FIRE_RISK).append('}')
              .append(",\"sensors\":[");
            boolean first = true;
            for (Map.Entry<String, SensorState> e : sensors.entrySet()) {
                SensorState s = e.getValue();
                if (!first) sb.append(',');
                first = false;
                sb.append("{\"id\":").append(q(e.getKey()))
                  .append(",\"temperature\":").append(num(s.last.temperature()))
                  .append(",\"humidity\":").append(num(s.last.humidity()))
                  .append(",\"state\":").append(q(AlertRules.state(s.last)))
                  .append(",\"timestamp\":").append(s.last.timestamp())
                  .append(",\"receivedAt\":").append(s.receivedAt)
                  .append(",\"history\":[");
                boolean f2 = true;
                for (SensorReading h : s.history) {
                    if (!f2) sb.append(',');
                    f2 = false;
                    sb.append('[').append(num(h.temperature())).append(',').append(num(h.humidity())).append(']');
                }
                sb.append("]}");
            }
            sb.append("],\"alerts\":[");
            first = true;
            for (Alert a : alerts) {
                if (!first) sb.append(',');
                first = false;
                sb.append("{\"sensorId\":").append(q(a.sensorId())).append(",\"kind\":").append(q(a.kind()))
                  .append(",\"temperature\":").append(num(a.temperature())).append(",\"humidity\":").append(num(a.humidity()))
                  .append(",\"timestamp\":").append(a.timestamp()).append('}');
            }
            sb.append("],\"interventions\":[");
            first = true;
            for (Intervention i : interventions) {
                if (!first) sb.append(',');
                first = false;
                Alert a = i.alert();
                sb.append("{\"sensorId\":").append(q(a.sensorId())).append(",\"kind\":").append(q(a.kind()))
                  .append(",\"subsystem\":").append(q(i.subsystem().name())).append(",\"label\":").append(q(i.subsystem().label()))
                  .append(",\"temperature\":").append(num(a.temperature())).append(",\"humidity\":").append(num(a.humidity()))
                  .append(",\"timestamp\":").append(a.timestamp()).append('}');
            }
            return sb.append("]}").toString();
        }
    }

    // ---------- HTTP / SSE ----------
    private static byte[] loadPage() throws IOException {
        try (InputStream in = WebServer.class.getResourceAsStream("/web/index.html")) {
            if (in == null) throw new IOException("Ressource /web/index.html introuvable (lance mvn compile)");
            return in.readAllBytes();
        }
    }

    private static void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, body.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(body); }
    }

    private static void write(OutputStream os, String chunk) throws IOException {
        synchronized (os) {
            os.write(chunk.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }
    }

    private static void events(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Content-Type", "text/event-stream; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.sendResponseHeaders(200, 0);
        OutputStream os = ex.getResponseBody();
        clients.add(os);
        try {
            write(os, "data: " + stateJson() + "\n\n");
            while (true) {
                Thread.sleep(15000);
                write(os, ": ping\n\n");
            }
        } catch (IOException | InterruptedException gone) {
            // client fermé
        } finally {
            clients.remove(os);
            try { os.close(); } catch (IOException ignored) {}
        }
    }

    private static void broadcast() {
        if (clients.isEmpty()) return;
        String chunk = "data: " + stateJson() + "\n\n";
        for (OutputStream os : clients) {
            try { write(os, chunk); } catch (IOException e) { clients.remove(os); }
        }
    }
}
