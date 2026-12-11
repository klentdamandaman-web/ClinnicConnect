package clinicconnect.model;

public enum FormStatus {
    WAITING("Waiting"), CALLED("Called");
    private final String label;
    FormStatus(String l) { label = l; }
    @Override public String toString() { return label; }
}
