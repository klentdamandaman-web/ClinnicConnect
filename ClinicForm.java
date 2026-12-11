package clinicconnect.model;

/** One consultation intake form (online or walk-in). All data is synthetic in the prototype. */
public class ClinicForm {
    public static final String WALKIN = "[walk-in]";

    private final int id;                // assigned in arrival order, so it also breaks priority ties
    private Severity severity;
    private final String submittedAt;
    private final String name;
    private final int age;
    private final String contact;
    private final String concern;
    private final String account;        // login username, or WALKIN
    private FormStatus status = FormStatus.WAITING;

    public ClinicForm(int id, Severity severity, String submittedAt, String name, int age,
                      String contact, String concern, String account) {
        this.id = id; this.severity = severity; this.submittedAt = submittedAt; this.name = name;
        this.age = age; this.contact = contact; this.concern = concern; this.account = account;
    }

    public int getId() { return id; }
    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity s) { this.severity = s; }
    public String getSubmittedAt() { return submittedAt; }
    public String getName() { return name; }
    public int getAge() { return age; }
    public String getContact() { return contact; }
    public String getConcern() { return concern; }
    public String getAccount() { return account; }
    public FormStatus getStatus() { return status; }
    public void setStatus(FormStatus s) { this.status = s; }
    public boolean isWalkIn() { return WALKIN.equals(account); }
    @Override public String toString() { return "Form#" + id + "[" + severity + "," + name + "," + status + "]"; }
}
