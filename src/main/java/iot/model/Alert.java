package iot.model;

/**
 * Alerte critique. Format de trame JMS :
 * ALERTE CRITIQUE;ID;TYPE;TEMPERATURE;HUMIDITE;TIMESTAMP
 */
public record Alert(String sensorId, String kind, double temperature, double humidity, long timestamp) {
    public static final String PREFIX = "ALERTE CRITIQUE";

    public String toWire() {
        return PREFIX + ";" + sensorId + ";" + kind + ";" + temperature + ";" + humidity + ";" + timestamp;
    }

    public static Alert fromWire(String wire) {
        String[] p = wire.trim().split(";");
        if (p.length != 6 || !PREFIX.equals(p[0])) {
            throw new IllegalArgumentException("Alerte attendue: " + PREFIX + ";ID;TYPE;temperature;humidite;timestamp");
        }
        return new Alert(p[1], p[2], Double.parseDouble(p[3]), Double.parseDouble(p[4]), Long.parseLong(p[5]));
    }
}
