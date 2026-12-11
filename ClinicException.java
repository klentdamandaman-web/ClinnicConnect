package clinicconnect.service;

/** User-facing error: invalid input, duplicate record, or access denied. */
public class ClinicException extends RuntimeException {
    public ClinicException(String message) { super(message); }
}
