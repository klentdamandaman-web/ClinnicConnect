package clinicconnect.service;

import clinicconnect.algo.HashSearchIndex;
import clinicconnect.algo.SearchResult;
import clinicconnect.ds.*;
import clinicconnect.model.*;
import java.text.SimpleDateFormat;
import java.util.Comparator;
import java.util.Date;

/**
 * Application logic. The web layer calls one method per user action; no algorithm
 * is written inside a request handler. Every staff-only method checks the role
 * of the acting account first (role-based access control).
 *
 * Data structures used (all custom, see clinicconnect.ds):
 *  - CustomArrayList         : all forms, medicines, doctors
 *  - SinglyLinkedList        : per-patient form history (newest at head)
 *  - BinaryHeapPriorityQueue : waiting queue, ordered by severity then arrival
 *  - CustomHashTable         : accounts, form-ID index, history index, word search index,
 *                              medicine index, doctor index
 */
public class ClinicService {
    public static final String[] SEARCH_FIELDS = {"All Fields", "Form ID", "Patient Name", "Contact",
            "Concern / Symptoms", "Severity", "Account"};

    /** Severity first (High, Moderate, Low); equal severity is served in arrival order (smaller ID first). */
    public static final Comparator<ClinicForm> QUEUE_ORDER = (a, b) -> {
        int bySeverity = Integer.compare(a.getSeverity().rank(), b.getSeverity().rank());
        return bySeverity != 0 ? bySeverity : Integer.compare(a.getId(), b.getId());
    };

    private final CustomHashTable<Account> accounts = new CustomHashTable<>();
    private final CustomArrayList<ClinicForm> forms = new CustomArrayList<>();
    private final CustomHashTable<ClinicForm> formIndex = new CustomHashTable<>();
    private final CustomHashTable<SinglyLinkedList<ClinicForm>> histories = new CustomHashTable<>();
    private final BinaryHeapPriorityQueue<ClinicForm> waiting = new BinaryHeapPriorityQueue<>(QUEUE_ORDER);
    private final LinkedStack<ClinicForm> undoStack = new LinkedStack<>();   // forms called, newest on top
    private final LinkedStack<ClinicForm> redoStack = new LinkedStack<>();   // forms undone, newest on top
    private final HashSearchIndex searchIndex = new HashSearchIndex();
    private final CustomHashTable<Medicine> medicineIndex = new CustomHashTable<>();
    private final CustomHashTable<Doctor> doctorIndex = new CustomHashTable<>();
    private final CustomArrayList<Medicine> medicines = new CustomArrayList<>();
    private final CustomArrayList<Doctor> doctors = new CustomArrayList<>();
    private final ClinicInfo clinic = new ClinicInfo();
    private int nextFormId = 1;
    private String storagePath;       // null = memory only (used by tests and benchmarks)

    // ------------------------------------------------------------------ setup

    public static ClinicService withSampleData(String storagePath) {
        ClinicService s = new ClinicService();
        s.seedSampleData();
        s.storagePath = storagePath;
        return s;
    }

    /** Loads the data file if it exists; otherwise creates synthetic sample data and saves it. */
    public static ClinicService openOrCreate(String path) {
        ClinicService s = new ClinicService();
        if (DataStorage.exists(path)) {
            DataStorage.load(s, path);
        } else {
            s.seedSampleData();
        }
        s.storagePath = path;
        s.save();
        return s;
    }

    /** Development-only synthetic data. Real patient data must never be loaded in this prototype. */
    public void seedSampleData() {
        addAccountInternal("staff", "staff123", Role.STAFF);
        addAccountInternal("patient", "patient123", Role.PATIENT);
        restoreMedicine(new Medicine("Paracetamol 500mg", 120));
        restoreMedicine(new Medicine("Amoxicillin 500mg", 8));
        restoreMedicine(new Medicine("Cetirizine 10mg", 0));
        restoreMedicine(new Medicine("Ibuprofen 200mg", 75));
        restoreDoctor(new Doctor("Dr. Santos", "General Medicine", "Mon-Fri 8:00-12:00", "Available"));
        restoreDoctor(new Doctor("Dr. Reyes", "Pediatrics", "Mon-Wed 1:00-5:00", "Busy"));
        restoreDoctor(new Doctor("Dr. Cruz", "Dentistry", "Thu-Sat 9:00-3:00", "On Leave"));
    }

    // ------------------------------------------------------------ accounts

    private void addAccountInternal(String username, String password, Role role) {
        String salt = PasswordHasher.newSalt();
        accounts.put(username, new Account(username, role, salt, PasswordHasher.hash(password, salt)));
    }

    public Account register(String username, String password) {
        String u = username == null ? "" : username.trim();
        if (u.isEmpty() || password == null || password.isEmpty())
            throw new ClinicException("Username and password are required.");
        if (!u.matches("[A-Za-z0-9._-]{3,20}"))
            throw new ClinicException("Username must be 3-20 characters: letters, digits, dot, dash or underscore.");
        if (password.length() < 6)
            throw new ClinicException("Password must have at least 6 characters.");
        if (u.equals(ClinicForm.WALKIN) || accounts.containsKey(u))
            throw new ClinicException("That username already exists.");
        addAccountInternal(u, password, Role.PATIENT);   // self-registration is always a patient account
        save();
        return accounts.get(u);
    }

    public Account login(String username, String password, Role expectedRole) {
        Account a = username == null ? null : accounts.get(username.trim());
        if (a == null || password == null || a.getRole() != expectedRole
                || !PasswordHasher.matches(password, a.getSalt(), a.getHash()))
            throw new ClinicException("Invalid username or password.");
        return a;
    }

    private static void requireStaff(Account actor) {
        if (actor == null || actor.getRole() != Role.STAFF)
            throw new ClinicException("Access denied: this action is for clinic staff only.");
    }

    // ------------------------------------------------------------------ forms

    /**
     * Validates and stores a consultation form. Patients submit under their own account;
     * staff submit walk-in forms. The form goes into the master array, the ID index,
     * the owner's history list and the priority queue.
     */
    public ClinicForm submitForm(Account actor, String name, String ageText, String contact,
                                 Severity severity, String concern) {
        if (actor == null) throw new ClinicException("Please log in first.");
        String n = name == null ? "" : name.trim();
        String c = concern == null ? "" : concern.trim();
        String ct = contact == null ? "" : contact.trim();
        if (n.isEmpty() || c.isEmpty()) throw new ClinicException("Please fill in the name and concern.");
        if (n.length() < 2 || n.length() > 60) throw new ClinicException("Name must be 2-60 characters.");
        if (c.length() > 500) throw new ClinicException("Concern must be at most 500 characters.");
        int age;
        try {
            age = Integer.parseInt(ageText == null ? "" : ageText.trim());
        } catch (NumberFormatException e) {
            throw new ClinicException("Please enter a valid age (0-120).");
        }
        if (age < 0 || age > 120) throw new ClinicException("Please enter a valid age (0-120).");
        String digits = ct.replaceAll("[ +\\-()]", "");
        if (!digits.matches("\\d{7,15}")) throw new ClinicException("Please enter a valid contact number (7-15 digits).");
        if (severity == null) throw new ClinicException("Please choose an illness severity.");

        String owner = actor.getRole() == Role.STAFF ? ClinicForm.WALKIN : actor.getUsername();
        String when = new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date());
        ClinicForm f = new ClinicForm(nextFormId++, severity, when, n, age, ct, c, owner);
        store(f);
        save();
        return f;
    }

    private void store(ClinicForm f) {
        forms.add(f);
        formIndex.put(String.valueOf(f.getId()), f);
        indexForSearch(f);
        if (!f.isWalkIn()) {
            SinglyLinkedList<ClinicForm> h = histories.get(f.getAccount());
            if (h == null) { h = new SinglyLinkedList<>(); histories.put(f.getAccount(), h); }
            h.addFirst(f);                         // newest at the head
        }
        if (f.getStatus() == FormStatus.WAITING) waiting.offer(f);
    }

    private void indexForSearch(ClinicForm f) {
        searchIndex.addText("name", f.getName(), f);
        searchIndex.addText("concern", f.getConcern(), f);
        searchIndex.addExact("contact", contactKey(f.getContact()), f);
        searchIndex.addExact("account", f.getAccount(), f);
        searchIndex.addExact("severity", f.getSeverity().label(), f);
    }

    private void unindexForSearch(ClinicForm f) {
        searchIndex.removeText("name", f.getName(), f);
        searchIndex.removeText("concern", f.getConcern(), f);
        searchIndex.removeExact("contact", contactKey(f.getContact()), f);
        searchIndex.removeExact("account", f.getAccount(), f);
        searchIndex.removeExact("severity", f.getSeverity().label(), f);
    }

    private static String contactKey(String contact) { return contact == null ? "" : contact.replaceAll("[ +\\-()]", ""); }

    /** History of one patient, newest first. A patient can only read their own history. */
    public SinglyLinkedList<ClinicForm> getHistory(Account actor, String owner) {
        if (actor == null) throw new ClinicException("Please log in first.");
        if (actor.getRole() == Role.PATIENT && !actor.getUsername().equals(owner))
            throw new ClinicException("Access denied: you can only view your own history.");
        SinglyLinkedList<ClinicForm> h = histories.get(owner);
        return h == null ? new SinglyLinkedList<>() : h;
    }

    /** Position (1-based) in the processing order, or 0 if the form is not waiting. O(n log n). */
    public int queuePosition(ClinicForm f) {
        if (f.getStatus() != FormStatus.WAITING) return 0;
        BinaryHeapPriorityQueue<ClinicForm> copy = waiting.copy();
        int pos = 0;
        while (!copy.isEmpty()) {
            pos++;
            if (copy.poll() == f) return pos;
        }
        return 0;
    }

    public int waitingCount() { return waiting.size(); }
    public int totalForms() { return forms.size(); }

    // -------------------------------------------------------- queue (staff)

    /** Waiting forms in true processing order, produced by draining a copy of the heap. */
    public CustomArrayList<ClinicForm> queueInOrder(Account actor) {
        requireStaff(actor);
        BinaryHeapPriorityQueue<ClinicForm> copy = waiting.copy();
        CustomArrayList<ClinicForm> out = new CustomArrayList<>(Math.max(4, copy.size()));
        while (!copy.isEmpty()) out.add(copy.poll());
        return out;
    }

    public ClinicForm peekNext(Account actor) {
        requireStaff(actor);
        if (waiting.isEmpty()) throw new ClinicException("The waiting queue is empty.");
        return waiting.peek();
    }

    /** Removes the highest-priority waiting form from the heap and marks it as called. */
    public ClinicForm callNext(Account actor) {
        requireStaff(actor);
        if (waiting.isEmpty()) throw new ClinicException("The waiting queue is empty.");
        ClinicForm f = waiting.poll();
        f.setStatus(FormStatus.CALLED);
        undoStack.push(f);
        redoStack.clear();                           // a new call starts a new history
        save();
        return f;
    }

    /** Pops the undo stack and puts the last called form back into the heap. */
    public ClinicForm undoLastCall(Account actor) {
        requireStaff(actor);
        while (!undoStack.isEmpty()) {
            ClinicForm f = undoStack.pop();
            if (formIndex.get(String.valueOf(f.getId())) == null || f.getStatus() != FormStatus.CALLED) continue;   // deleted or changed meanwhile
            f.setStatus(FormStatus.WAITING);
            waiting.offer(f);
            redoStack.push(f);
            save();
            return f;
        }
        throw new ClinicException("Nothing to undo.");
    }

    /** Pops the redo stack and calls that form again (removes it from the heap). */
    public ClinicForm redoLastCall(Account actor) {
        requireStaff(actor);
        while (!redoStack.isEmpty()) {
            ClinicForm f = redoStack.pop();
            if (formIndex.get(String.valueOf(f.getId())) == null || f.getStatus() != FormStatus.WAITING) continue;
            waiting.remove(f);
            f.setStatus(FormStatus.CALLED);
            undoStack.push(f);
            save();
            return f;
        }
        throw new ClinicException("Nothing to redo.");
    }

    public int undoCount() { return undoStack.size(); }
    public int redoCount() { return redoStack.size(); }

    /** Staff re-assess the severity. The heap is repaired with an explicit priority update. */
    public void changeSeverity(Account actor, int formId, Severity newSeverity) {
        requireStaff(actor);
        ClinicForm f = requireForm(formId);
        if (f.getStatus() != FormStatus.WAITING) throw new ClinicException("Only waiting forms can be changed.");
        if (newSeverity == null) throw new ClinicException("Please choose a severity.");
        searchIndex.removeExact("severity", f.getSeverity().label(), f);
        f.setSeverity(newSeverity);
        searchIndex.addExact("severity", newSeverity.label(), f);
        waiting.updatePriority(f);
        save();
    }

    public void deleteForm(Account actor, int formId) {
        requireStaff(actor);
        ClinicForm f = requireForm(formId);
        forms.remove(f);
        formIndex.remove(String.valueOf(formId));
        waiting.remove(f);
        unindexForSearch(f);
        if (!f.isWalkIn()) {
            SinglyLinkedList<ClinicForm> h = histories.get(f.getAccount());
            if (h != null) h.remove(f);
        }
        save();
    }

    private ClinicForm requireForm(int id) {
        ClinicForm f = formIndex.get(String.valueOf(id));
        if (f == null) throw new ClinicException("Form #" + id + " was not found.");
        return f;
    }

    public ClinicForm getForm(Account actor, int id) {
        requireStaff(actor);
        return requireForm(id);
    }

    public CustomArrayList<ClinicForm> allForms(Account actor) {
        requireStaff(actor);
        return forms;
    }

    /** Heap array in level order, for the visual heap panel. */
    public CustomArrayList<ClinicForm> heapSnapshot(Account actor) {
        requireStaff(actor);
        CustomArrayList<ClinicForm> out = new CustomArrayList<>();
        for (int i = 0; i < waiting.size(); i++) out.add(waiting.itemAt(i));
        return out;
    }

    public boolean heapIsValid() { return waiting.isValidHeap(); }

    // ---------------------------------------------------------------- search

    /**
     * Every search is answered from a hash index; the master array is never scanned.
     * Form ID: one lookup in the ID index. Name and concern: one lookup per word of the query (all words must match).
     * Contact, severity and account: one lookup of the exact value. "All Fields" combines the lookups and removes duplicates.
     * The result reports the method and the number of hash-table operations used.
     */
    public SearchResult<ClinicForm> search(Account actor, String query, String field) {
        requireStaff(actor);
        String q = query == null ? "" : query.trim().toLowerCase();
        if (q.isEmpty()) throw new ClinicException("Please enter a search term.");
        final String fld = field == null ? "All Fields" : field;
        searchIndex.resetOperations();
        CustomArrayList<ClinicForm> hits;
        int idOps = 0;
        switch (fld) {
            case "Form ID": {
                hits = new CustomArrayList<>();
                ClinicForm f = formIndex.get(q);
                idOps = 1;
                if (f != null) hits.add(f);
                break;
            }
            case "Patient Name":        hits = searchIndex.searchText("name", q); break;
            case "Concern / Symptoms":  hits = searchIndex.searchText("concern", q); break;
            case "Contact":             hits = searchIndex.searchExact("contact", contactKey(q)); break;
            case "Severity":            hits = searchIndex.searchExact("severity", q); break;
            case "Account":             hits = searchIndex.searchExact("account", q); break;
            default: {
                hits = new CustomArrayList<>();
                CustomHashTable<ClinicForm> seen = new CustomHashTable<>();
                ClinicForm byId = formIndex.get(q);
                idOps = 1;
                if (byId != null) searchIndex.unionInto(hits, one(byId), seen);
                searchIndex.unionInto(hits, searchIndex.searchText("name", q), seen);
                searchIndex.unionInto(hits, searchIndex.searchText("concern", q), seen);
                searchIndex.unionInto(hits, searchIndex.searchExact("contact", contactKey(q)), seen);
                searchIndex.unionInto(hits, searchIndex.searchExact("severity", q), seen);
                searchIndex.unionInto(hits, searchIndex.searchExact("account", q), seen);
                HashSearchIndex.sortById(hits);
            }
        }
        return new SearchResult<>(hits, searchIndex.operations() + idOps, "Hash index lookup");
    }

    private static CustomArrayList<ClinicForm> one(ClinicForm f) {
        CustomArrayList<ClinicForm> l = new CustomArrayList<>(1); l.add(f); return l;
    }

    // ------------------------------------------------------------ medicines

    public CustomArrayList<Medicine> medicines() { return medicines; }

    public Medicine addMedicine(Account actor, String name, String stockText) {
        requireStaff(actor);
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) throw new ClinicException("Medicine name is required.");
        if (findMedicine(n) != null) throw new ClinicException("That medicine already exists.");
        Medicine m = new Medicine(n, parseStock(stockText));
        restoreMedicine(m);
        save();
        return m;
    }

    public void updateStock(Account actor, String name, String stockText) {
        requireStaff(actor);
        Medicine m = findMedicine(name);
        if (m == null) throw new ClinicException("Medicine not found.");
        m.setStock(parseStock(stockText));
        save();
    }

    public void removeMedicine(Account actor, String name) {
        requireStaff(actor);
        Medicine m = findMedicine(name);
        if (m == null) throw new ClinicException("Medicine not found.");
        medicines.remove(m);
        medicineIndex.remove(key(m.getName()));
        save();
    }

    private Medicine findMedicine(String name) {
        if (name == null) return null;
        return medicineIndex.get(key(name));
    }

    private static int parseStock(String text) {
        int v;
        try {
            v = Integer.parseInt(text == null ? "" : text.trim());
        } catch (NumberFormatException e) {
            throw new ClinicException("Stock must be a whole number.");
        }
        if (v < 0) throw new ClinicException("Stock cannot be negative.");
        if (v > 100000) throw new ClinicException("Stock cannot be more than 100000.");
        return v;
    }

    // -------------------------------------------------------------- doctors

    public CustomArrayList<Doctor> doctors() { return doctors; }
    public ClinicInfo clinic() { return clinic; }

    public Doctor addDoctor(Account actor, String name, String specialty, String schedule, String status) {
        requireStaff(actor);
        String n = name == null ? "" : name.trim();
        if (n.isEmpty() || specialty == null || specialty.trim().isEmpty() || schedule == null || schedule.trim().isEmpty())
            throw new ClinicException("Name, specialty and schedule are required.");
        if (findDoctor(n) != null) throw new ClinicException("That doctor already exists.");
        Doctor d = new Doctor(n, specialty.trim(), schedule.trim(), validDoctorStatus(status));
        restoreDoctor(d);
        save();
        return d;
    }

    public void setDoctorStatus(Account actor, String name, String status) {
        requireStaff(actor);
        Doctor d = findDoctor(name);
        if (d == null) throw new ClinicException("Doctor not found.");
        d.setStatus(validDoctorStatus(status));
        save();
    }

    public void removeDoctor(Account actor, String name) {
        requireStaff(actor);
        Doctor d = findDoctor(name);
        if (d == null) throw new ClinicException("Doctor not found.");
        doctors.remove(d);
        doctorIndex.remove(key(d.getName()));
        save();
    }

    public void setClinic(Account actor, String status, String hours) {
        requireStaff(actor);
        boolean ok = false;
        for (String s : ClinicInfo.STATUSES) if (s.equals(status)) ok = true;
        if (!ok) throw new ClinicException("Clinic status must be Open or Closed.");
        if (hours == null || hours.trim().isEmpty()) throw new ClinicException("Opening hours are required.");
        clinic.setStatus(status);
        clinic.setHours(hours.trim());
        save();
    }

    private Doctor findDoctor(String name) {
        if (name == null) return null;
        return doctorIndex.get(key(name));
    }

    private static String validDoctorStatus(String s) {
        for (String v : Doctor.STATUSES) if (v.equals(s)) return v;
        throw new ClinicException("Doctor status must be Available, Busy or On Leave.");
    }

    // ------------------------------------------------------------ internals

    private static String key(String name) { return name.trim().toLowerCase(); }

    public void save() {
        if (storagePath != null) DataStorage.save(this, storagePath);
    }

    // Package-private accessors for DataStorage and tests.
    CustomHashTable<Account> accounts() { return accounts; }
    CustomArrayList<ClinicForm> formsInternal() { return forms; }
    int nextFormId() { return nextFormId; }
    void setNextFormId(int v) { nextFormId = v; }
    void restoreForm(ClinicForm f) { store(f); }
    void restoreMedicine(Medicine m) { medicines.add(m); medicineIndex.put(key(m.getName()), m); }
    void restoreDoctor(Doctor d) { doctors.add(d); doctorIndex.put(key(d.getName()), d); }
    public int searchIndexKeys() { return searchIndex.keyCount(); }
    public Account accountOf(String username) { return accounts.get(username); }
    public int accountCount() { return accounts.size(); }
    public int accountTableCapacity() { return accounts.capacity(); }
    public void setStoragePath(String p) { storagePath = p; }
}
