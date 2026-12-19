package iot.model;

/** Sous-systèmes d'intervention simulés. */
public enum Subsystem {
    COOLING("Refroidissement"),
    MAINTENANCE("Maintenance"),
    SECURITY("Sécurité");

    private final String label;

    Subsystem(String label) { this.label = label; }

    public String label() { return label; }
}
