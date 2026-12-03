import javax.swing.*;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

/* ---------- Model: inheritance + method overriding ---------- */
class Subject {
    protected String name;
    protected int attended, total, remaining;

    Subject(String name, int attended, int total, int remaining) {
        this.name = name;
        this.attended = attended;
        this.total = total;
        this.remaining = remaining;
    }

    int getRequiredPercent() { return 75; }
    String getType() { return "Theory"; }

    void markPresent() {
        attended++;
        total++;
        if (remaining > 0) remaining--;
    }

    void markAbsent() {
        total++;
        if (remaining > 0) remaining--;
    }

    double getPercentage() {
        return total == 0 ? 0 : attended * 100.0 / total;
    }

    int safeAbsencesNow() {
        double r = getRequiredPercent() / 100.0;
        return Math.max((int) Math.floor(attended / r - total + 0.000001), 0);
    }

    int mustAttendOfRemaining() {
        double r = getRequiredPercent() / 100.0;
        return Math.max((int) Math.ceil(r * (total + remaining) - attended - 0.000001), 0);
    }

    // -1 means the target is impossible this semester
    int canStillMiss() {
        int must = mustAttendOfRemaining();
        return must > remaining ? -1 : remaining - must;
    }

    int classesInARowNeeded() {
        if (getPercentage() >= getRequiredPercent()) return 0;
        double r = getRequiredPercent() / 100.0;
        return (int) Math.ceil((r * total - attended) / (1 - r) - 0.000001);
    }

    double whatIfSkip(int n) {
        return attended * 100.0 / (total + n);
    }

    String getStatus() {
        double p = getPercentage();
        int req = getRequiredPercent();
        if (p >= req + 5) return "SAFE";
        if (p >= req) return "WARNING";
        return "DANGER";
    }
}

class LabSubject extends Subject {
    LabSubject(String name, int attended, int total, int remaining) {
        super(name, attended, total, remaining);
    }

    @Override int getRequiredPercent() { return 80; }
    @Override String getType() { return "Lab"; }
}

/* ---------- View + controller ---------- */
public class AttendancePredictor extends JFrame {

    private static final Path SAVE_FILE = Paths.get("attendance.csv");
    private static final Color SAFE = new Color(191, 238, 191);
    private static final Color WARN = new Color(255, 233, 138);
    private static final Color DANGER = new Color(255, 180, 180);

    private final List<Subject> subjects = new ArrayList<>();
    private int selected = -1;
    private boolean updating = false;

    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Subject", "Type", "Attended", "Total", "Attendance %", "Can miss now", "Status"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);

    private final JTextField nameField = new JTextField();
    private final JComboBox<String> typeBox = new JComboBox<>(new String[]{"Theory", "Lab"});
    private final JTextField attField = new JTextField();
    private final JTextField totField = new JTextField();
    private final JTextField remField = new JTextField();
    private final JTextField skipField = new JTextField(5);

    private final JLabel msgLabel = new JLabel(" ");
    private final JLabel whatIfLabel = new JLabel(" ");
    private final JLabel sumLabel = new JLabel(" ");
    private final JTextArea detailArea = new JTextArea(5, 40);

    public AttendancePredictor() {
        super("Attendance Predictor");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        buildUI();
        load();
        refresh();
        pack();
        setMinimumSize(new Dimension(900, 520));
        setLocationRelativeTo(null);
    }

    /* ----- UI construction ----- */
    private void buildUI() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        // Header
        JPanel header = new JPanel(new GridLayout(2, 1));
        JLabel title = new JLabel("Attendance Predictor");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        JLabel sub = new JLabel("How many classes can I miss? Enter each subject once and get instant predictions.");
        sub.setForeground(Color.GRAY);
        header.add(title);
        header.add(sub);
        root.add(header, BorderLayout.NORTH);

        // Table (center)
        table.setRowHeight(26);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(6).setCellRenderer(new StatusRenderer());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || updating) return;
            selected = table.getSelectedRow();
            whatIfLabel.setText(" ");
            showDetails();
        });
        JScrollPane tableScroll = new JScrollPane(table);
        JPanel tablePanel = new JPanel(new BorderLayout());
        tablePanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createEtchedBorder(), "Subjects", TitledBorder.LEFT, TitledBorder.TOP));
        tablePanel.add(tableScroll, BorderLayout.CENTER);
        JButton sampleBtn = new JButton("Load sample data");
        sampleBtn.addActionListener(e -> loadSample());
        JPanel tableFoot = new JPanel(new FlowLayout(FlowLayout.LEFT));
        tableFoot.add(sampleBtn);
        tablePanel.add(tableFoot, BorderLayout.SOUTH);
        root.add(tablePanel, BorderLayout.CENTER);

        // Form (east)
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createEtchedBorder(), "Add subject", TitledBorder.LEFT, TitledBorder.TOP));
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(3, 6, 0, 6);
        int row = 0;
        row = addField(form, g, row, "Subject name", nameField);
        row = addField(form, g, row, "Type", typeBox);
        row = addField(form, g, row, "Classes attended", attField);
        row = addField(form, g, row, "Total classes held", totField);
        row = addField(form, g, row, "Classes remaining", remField);

        JButton addBtn = new JButton("Add Subject");
        JButton delBtn = new JButton("Delete");
        JButton presBtn = new JButton("Mark Present");
        JButton absBtn = new JButton("Mark Absent");
        addBtn.addActionListener(e -> addSubject());
        delBtn.addActionListener(e -> removeSubject());
        presBtn.addActionListener(e -> mark(true));
        absBtn.addActionListener(e -> mark(false));

        JPanel btns = new JPanel(new GridLayout(2, 2, 8, 8));
        btns.add(addBtn); btns.add(delBtn); btns.add(presBtn); btns.add(absBtn);
        g.gridy = row++; g.insets = new Insets(12, 6, 0, 6);
        form.add(btns, g);

        g.gridy = row++; g.insets = new Insets(10, 6, 6, 6);
        form.add(msgLabel, g);

        g.gridy = row; g.weighty = 1; g.fill = GridBagConstraints.BOTH;
        form.add(Box.createVerticalGlue(), g);
        form.setPreferredSize(new Dimension(290, 0));
        root.add(form, BorderLayout.EAST);

        // Prediction (south)
        JPanel pred = new JPanel(new BorderLayout(0, 8));
        pred.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createEtchedBorder(), "Prediction", TitledBorder.LEFT, TitledBorder.TOP));
        JPanel simRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        JButton simBtn = new JButton("Simulate");
        simBtn.addActionListener(e -> simulate());
        simRow.add(new JLabel("What if I skip the next"));
        simRow.add(skipField);
        simRow.add(new JLabel("classes?"));
        simRow.add(simBtn);
        simRow.add(whatIfLabel);
        pred.add(simRow, BorderLayout.NORTH);

        detailArea.setEditable(false);
        detailArea.setOpaque(false);
        detailArea.setLineWrap(true);
        detailArea.setWrapStyleWord(true);
        pred.add(detailArea, BorderLayout.CENTER);

        sumLabel.setFont(sumLabel.getFont().deriveFont(Font.BOLD));
        pred.add(sumLabel, BorderLayout.SOUTH);

        // The south area sits below table + form
        JPanel center = new JPanel(new BorderLayout(12, 12));
        center.add(tablePanel, BorderLayout.CENTER);
        center.add(form, BorderLayout.EAST);
        center.add(pred, BorderLayout.SOUTH);
        root.remove(tablePanel);
        root.remove(form);
        root.add(center, BorderLayout.CENTER);

        setContentPane(root);
    }

    private int addField(JPanel p, GridBagConstraints g, int row, String label, JComponent field) {
        JLabel l = new JLabel(label);
        l.setForeground(Color.DARK_GRAY);
        g.gridy = row++; g.insets = new Insets(8, 6, 0, 6);
        p.add(l, g);
        g.gridy = row++; g.insets = new Insets(2, 6, 0, 6);
        p.add(field, g);
        return row;
    }

    /* ----- Status cell colours ----- */
    private static class StatusRenderer extends DefaultTableCellRenderer {
        StatusRenderer() { setHorizontalAlignment(CENTER); }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int r, int c) {
            super.getTableCellRendererComponent(t, v, sel, focus, r, c);
            String s = String.valueOf(v);
            setBackground(s.equals("SAFE") ? SAFE : s.equals("WARNING") ? WARN : DANGER);
            setForeground(new Color(22, 32, 43));
            setFont(getFont().deriveFont(Font.BOLD));
            return this;
        }
    }

    /* ----- Persistence (replaces localStorage) ----- */
    private void save() {
        List<String> lines = new ArrayList<>();
        for (Subject s : subjects)
            lines.add(s.getType() + "," + s.name + "," + s.attended + "," + s.total + "," + s.remaining);
        try {
            Files.write(SAVE_FILE, lines);
        } catch (IOException e) {
            say("Could not save data: " + e.getMessage(), true);
        }
    }

    private void load() {
        subjects.clear();
        if (!Files.exists(SAVE_FILE)) return;
        try {
            for (String line : Files.readAllLines(SAVE_FILE)) {
                String[] p = line.split(",");
                if (p.length < 5) continue;
                int a = Integer.parseInt(p[2].trim());
                int t = Integer.parseInt(p[3].trim());
                int r = Integer.parseInt(p[4].trim());
                subjects.add(p[0].equals("Lab") ? new LabSubject(p[1], a, t, r) : new Subject(p[1], a, t, r));
            }
        } catch (IOException | NumberFormatException e) {
            subjects.clear();
        }
    }

    /* ----- Display ----- */
    private void say(String text, boolean isError) {
        msgLabel.setForeground(isError ? new Color(192, 57, 43) : Color.GRAY);
        msgLabel.setText(text.isEmpty() ? " " : text);
    }

    private void refresh() {
        updating = true;
        model.setRowCount(0);
        for (Subject s : subjects) {
            model.addRow(new Object[]{s.name, s.getType(), s.attended, s.total,
                    String.format("%.1f", s.getPercentage()), s.safeAbsencesNow(), s.getStatus()});
        }
        if (selected >= 0 && selected < subjects.size())
            table.setRowSelectionInterval(selected, selected);
        else
            table.clearSelection();
        updating = false;

        showDetails();

        if (!subjects.isEmpty()) {
            int a = 0, t = 0;
            Subject weakest = subjects.get(0);
            for (Subject s : subjects) {
                a += s.attended;
                t += s.total;
                if (s.getPercentage() < weakest.getPercentage()) weakest = s;
            }
            sumLabel.setText(String.format("Overall attendance: %.1f%%  |  Weakest subject: %s (%.1f%%)",
                    t == 0 ? 0.0 : a * 100.0 / t, weakest.name, weakest.getPercentage()));
        } else {
            sumLabel.setText(" ");
        }
    }

    private void showDetails() {
        if (selected < 0 || selected >= subjects.size()) {
            detailArea.setText("Select a subject in the table to see its predictions.");
            return;
        }
        Subject s = subjects.get(selected);
        int req = s.getRequiredPercent();
        StringBuilder sb = new StringBuilder();
        sb.append(s.name).append(" (").append(s.getType()).append(", needs ").append(req).append("%)\n");
        sb.append(String.format("Current attendance: %.1f%%\n", s.getPercentage()));
        sb.append("Classes you can miss right now: ").append(s.safeAbsencesNow()).append("\n");

        if (s.remaining == 0)
            sb.append("No remaining classes entered.\n");
        else if (s.canStillMiss() < 0)
            sb.append("Target not possible this semester, even if you attend all ")
              .append(s.remaining).append(" remaining classes.\n");
        else
            sb.append("Of the remaining ").append(s.remaining).append(" classes: attend at least ")
              .append(s.mustAttendOfRemaining()).append(", you can miss ").append(s.canStillMiss()).append(".\n");

        if (s.classesInARowNeeded() > 0)
            sb.append("Attend ").append(s.classesInARowNeeded()).append(" classes in a row to reach ")
              .append(req).append("%.\n");

        detailArea.setText(sb.toString());
    }

    /* ----- Actions ----- */
    // Returns -1 if the text is not a whole number >= 0
    private int whole(JTextField f) {
        String v = f.getText().trim();
        if (!v.matches("\\d+")) return -1;
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void addSubject() {
        String name = nameField.getText().trim().replace(",", " ");
        if (name.isEmpty()) { say("Please enter a subject name.", true); return; }
        int a = whole(attField), t = whole(totField), r = whole(remField);
        if (a < 0 || t < 0 || r < 0) { say("Please enter whole numbers (0 or more) in the number boxes.", true); return; }
        if (t < 1) { say("Total classes must be at least 1.", true); return; }
        if (a > t) { say("Attended classes cannot be more than total classes.", true); return; }

        subjects.add("Lab".equals(typeBox.getSelectedItem())
                ? new LabSubject(name, a, t, r)
                : new Subject(name, a, t, r));
        selected = subjects.size() - 1;
        nameField.setText(""); attField.setText(""); totField.setText(""); remField.setText("");
        save();
        say("Added " + name + ".", false);
        refresh();
    }

    private boolean needSelection() {
        if (selected < 0 || selected >= subjects.size()) {
            say("Select a subject in the table first.", true);
            return false;
        }
        return true;
    }

    private void mark(boolean present) {
        if (!needSelection()) return;
        Subject s = subjects.get(selected);
        if (present) s.markPresent(); else s.markAbsent();
        save();
        say("", false);
        refresh();
    }

    private void removeSubject() {
        if (!needSelection()) return;
        Subject gone = subjects.remove(selected);
        selected = -1;
        save();
        say("Deleted " + gone.name + ".", false);
        refresh();
    }

    private void simulate() {
        if (!needSelection()) return;
        int n = whole(skipField);
        if (n < 0) { say("Enter a whole number of classes to skip.", true); return; }
        Subject s = subjects.get(selected);
        double p = s.whatIfSkip(n);
        whatIfLabel.setText(String.format("New attendance: %.1f%% (%s)", p,
                p >= s.getRequiredPercent() ? "still OK" : "BELOW the required %"));
        say("", false);
    }

    private void loadSample() {
        subjects.clear();
        subjects.add(new Subject("java", 36, 40, 8));
        subjects.add(new Subject("PHP", 30, 40, 20));
        subjects.add(new Subject("DS", 24, 40, 15));
        subjects.add(new LabSubject("JAVA", 34, 40, 8));
        subjects.add(new LabSubject("PHP LAB", 30, 40, 10));
        selected = -1;
        save();
        refresh();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new AttendancePredictor().setVisible(true));
    }
}
