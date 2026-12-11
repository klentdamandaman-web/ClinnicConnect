package clinicconnect.service;

import clinicconnect.ds.CustomArrayList;
import clinicconnect.model.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/**
 * Saves and loads the clinic data in a plain text file (one record per line, fields separated by '|').
 * Passwords are stored only as salted hashes. The file is NOT encrypted, so it must hold synthetic data only.
 */
public final class DataStorage {
    private DataStorage() {}

    public static boolean exists(String path) { return Files.exists(Paths.get(path)); }

    public static void save(ClinicService s, String path) {
        StringBuilder sb = new StringBuilder();
        sb.append("V|1\n");
        sb.append("N|").append(s.nextFormId()).append('\n');
        CustomArrayList<String> names = s.accounts().keys();
        for (int i = 0; i < names.size(); i++) {
            Account a = s.accounts().get(names.get(i));
            sb.append("A|").append(esc(a.getUsername())).append('|').append(a.getRole()).append('|')
              .append(a.getSalt()).append('|').append(a.getHash()).append('\n');
        }
        for (ClinicForm f : s.formsInternal()) {
            sb.append("F|").append(f.getId()).append('|').append(f.getSeverity().name()).append('|')
              .append(esc(f.getSubmittedAt())).append('|').append(esc(f.getName())).append('|').append(f.getAge()).append('|')
              .append(esc(f.getContact())).append('|').append(esc(f.getConcern())).append('|').append(esc(f.getAccount()))
              .append('|').append(f.getStatus().name()).append('\n');
        }
        for (Medicine m : s.medicines()) sb.append("M|").append(esc(m.getName())).append('|').append(m.getStock()).append('\n');
        for (Doctor d : s.doctors())
            sb.append("D|").append(esc(d.getName())).append('|').append(esc(d.getSpecialty())).append('|')
              .append(esc(d.getSchedule())).append('|').append(esc(d.getStatus())).append('\n');
        sb.append("C|").append(esc(s.clinic().getStatus())).append('|').append(esc(s.clinic().getHours())).append('\n');
        try {
            Path p = Paths.get(path);
            Path tmp = Paths.get(path + ".tmp");
            Files.write(tmp, sb.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ClinicException("Could not save data: " + e.getMessage());
        }
    }

    public static void load(ClinicService s, String path) {
        try {
            for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
                if (line.isEmpty()) continue;
                String[] p = split(line);
                switch (p[0]) {
                    case "N": s.setNextFormId(Integer.parseInt(p[1])); break;
                    case "A": s.accounts().put(p[1], new Account(p[1], Role.valueOf(p[2]), p[3], p[4])); break;
                    case "F": {
                        ClinicForm f = new ClinicForm(Integer.parseInt(p[1]), Severity.valueOf(p[2]), p[3], p[4],
                                Integer.parseInt(p[5]), p[6], p[7], p[8]);
                        f.setStatus(FormStatus.valueOf(p[9]));
                        s.restoreForm(f);
                        break;
                    }
                    case "M": s.restoreMedicine(new Medicine(p[1], Integer.parseInt(p[2]))); break;
                    case "D": s.restoreDoctor(new Doctor(p[1], p[2], p[3], p[4])); break;
                    case "C": s.clinic().setStatus(p[1]); s.clinic().setHours(p[2]); break;
                    default: break;
                }
            }
        } catch (IOException | RuntimeException e) {
            throw new ClinicException("Could not read the data file: " + e.getMessage());
        }
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("|", "\\p").replace("\n", "\\n").replace("\r", "");
    }

    private static String[] split(String line) {
        CustomArrayList<String> parts = new CustomArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '|') { parts.add(cur.toString()); cur.setLength(0); }
            else if (c == '\\' && i + 1 < line.length()) {
                char n = line.charAt(++i);
                cur.append(n == 'p' ? '|' : n == 'n' ? '\n' : n);
            } else cur.append(c);
        }
        parts.add(cur.toString());
        String[] out = new String[parts.size()];
        for (int i = 0; i < out.length; i++) out[i] = parts.get(i);
        return out;
    }
}
