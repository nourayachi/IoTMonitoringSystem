package iot.alerts;

import iot.model.SensorReading;
import iot.model.Subsystem;
import java.util.ArrayList;
import java.util.List;

/** Seuils de simulation et règles de routage, partagés par AlertService et Dashboard. */
public final class AlertRules {
    public static final double TEMP_CRITICAL = 40.0;      // > 40 °C  -> Refroidissement
    public static final double HUMIDITY_CRITICAL = 80.0;  // > 80 %   -> Maintenance
    public static final double TEMP_FIRE_RISK = 50.0;     // > 50 °C  -> Sécurité (en plus du refroidissement)

    private AlertRules() {}

    public static boolean isCritical(SensorReading r) {
        return r.temperature() > TEMP_CRITICAL || r.humidity() > HUMIDITY_CRITICAL;
    }

    public static String state(SensorReading r) {
        return isCritical(r) ? "CRITIQUE" : "NORMAL";
    }

    public static String kind(SensorReading r) {
        boolean hot = r.temperature() > TEMP_CRITICAL;
        boolean humid = r.humidity() > HUMIDITY_CRITICAL;
        return hot && humid ? "TEMP_HUMIDITY" : hot ? "TEMPERATURE" : "HUMIDITY";
    }

    /** Sous-systèmes à prévenir (une alerte peut en concerner plusieurs). */
    public static List<Subsystem> route(SensorReading r) {
        List<Subsystem> targets = new ArrayList<>();
        if (r.temperature() > TEMP_CRITICAL) targets.add(Subsystem.COOLING);
        if (r.humidity() > HUMIDITY_CRITICAL) targets.add(Subsystem.MAINTENANCE);
        if (r.temperature() > TEMP_FIRE_RISK) targets.add(Subsystem.SECURITY);
        return targets;
    }
}
