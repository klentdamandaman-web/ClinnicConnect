package clinicconnect.model;

/** Self-reported illness severity. Lower rank is served first. */
public enum Severity {
    HIGH("High", 0), MODERATE("Moderate", 1), LOW("Low", 2);

    private final String label;
    private final int rank;
    Severity(String label, int rank) { this.label = label; this.rank = rank; }
    public String label() { return label; }
    public int rank() { return rank; }
    @Override public String toString() { return label; }

    public static Severity fromLabel(String s) {
        for (Severity v : values()) if (v.label.equalsIgnoreCase(s)) return v;
        throw new IllegalArgumentException("Unknown severity: " + s);
    }
}
