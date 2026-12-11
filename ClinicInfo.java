package clinicconnect.model;

public class ClinicInfo {
    public static final String[] STATUSES = {"Open", "Closed"};
    private String status = "Open";
    private String hours = "Mon-Sat 8:00 AM - 5:00 PM";
    public String getStatus() { return status; }
    public void setStatus(String s) { status = s; }
    public String getHours() { return hours; }
    public void setHours(String h) { hours = h; }
}
