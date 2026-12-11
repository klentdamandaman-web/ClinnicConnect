package clinicconnect.model;

/** Doctor record. The status is set manually by clinic staff, not derived from the schedule. */
public class Doctor {
    public static final String[] STATUSES = {"Available", "Busy", "On Leave"};
    private String name, specialty, schedule, status;

    public Doctor(String name, String specialty, String schedule, String status) {
        this.name = name; this.specialty = specialty; this.schedule = schedule; this.status = status;
    }
    public String getName() { return name; }
    public String getSpecialty() { return specialty; }
    public String getSchedule() { return schedule; }
    public String getStatus() { return status; }
    public void setStatus(String s) { status = s; }
}
