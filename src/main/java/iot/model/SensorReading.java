package iot.model;

import java.time.Instant;

public record SensorReading(String sensorId, double temperature, double humidity, long timestamp) {
    public String toWire() { return sensorId + ";" + temperature + ";" + humidity + ";" + timestamp; }
    public static SensorReading fromWire(String wire) {
        String[] parts = wire.trim().split(";");
        if (parts.length != 4) throw new IllegalArgumentException("Trame attendue: ID;temperature;humidite;timestamp");
        String id = parts[0].trim();
        if (!id.matches("[A-Za-z0-9_-]{1,20}")) throw new IllegalArgumentException("ID capteur invalide");
        double temp = Double.parseDouble(parts[1]);
        double humidity = Double.parseDouble(parts[2]);
        long ts = Long.parseLong(parts[3]);
        if (!Double.isFinite(temp) || temp < -50 || temp > 100) throw new IllegalArgumentException("Temperature hors plage (-50..100)");
        if (!Double.isFinite(humidity) || humidity < 0 || humidity > 100) throw new IllegalArgumentException("Humidite hors plage (0..100)");
        return new SensorReading(id, temp, humidity, ts);
    }
    public String timeLabel() { return Instant.ofEpochMilli(timestamp).toString(); }
}
