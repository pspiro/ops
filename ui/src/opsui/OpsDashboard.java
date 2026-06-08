package opsui;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Ops Dashboard — a read-only Swing viewer for the file-based ops/ work queue.
 *
 * It only ever READS from the ops directory. There are no controls that write,
 * move, or delete files, so it cannot corrupt or race the orchestrator.
 *
 * Run:  java -cp out opsui.OpsDashboard [opsDir]
 * (run.ps1 / run.bat compile + launch and pass the ops dir automatically.)
 */
public class OpsDashboard extends JFrame {

    // Queue columns, in display order. The folder name IS the authoritative status.
    // The canonical state machine (/process-queue + ops/README.md) has exactly
    // three states — inbox, blocked, completed. Tasks are worked inline; there
    // are no triaged/in-review/shipped folders.
    static final String[] COLUMNS = {
        "inbox", "blocked", "completed"
    };

    static Color statusColor(String col) {
        switch (col) {
            case "inbox":     return new Color(0x2563EB); // blue
            case "blocked":   return new Color(0xDC2626); // red
            case "completed": return new Color(0x16A34A); // green
            default:          return new Color(0x6B7280); // slate
        }
    }

    static final Color BG       = new Color(0xF3F4F6);
    static final Color PANEL_BG = new Color(0xFFFFFF);
    static final Color COL_BG   = new Color(0xECEEF1);
    static final Color INK      = new Color(0x111827);
    static final Color MUTED    = new Color(0x6B7280);
    static final Font  UI_FONT  = new Font("Segoe UI", Font.PLAIN, 13);
    static final Font  MONO     = new Font("Consolas", Font.PLAIN, 12);

    private final Path opsDir;

    // status bar
    private final JLabel countsLabel   = new JLabel();
    private final JLabel pauseChip      = new JLabel();
    private final JLabel refreshedLabel = new JLabel();

    // status tab
    private final JPanel statusContent = new JPanel();

    // board
    private final Map<String, JPanel> columnBodies = new LinkedHashMap<>();
    private final JPanel detailPane = new JPanel();
    private String selectedItemId = null;
    private final Map<String, WorkItem> itemsById = new HashMap<>();

    // schedule
    private DefaultTableModel scheduleModel;
    private JTable scheduleTable;
    private final JTextArea scheduleCommand = new JTextArea();
    private List<ScheduleTask> scheduleTasks = new ArrayList<>();

    // digests
    private final DefaultListModel<String> digestListModel = new DefaultListModel<>();
    private JList<String> digestList;
    private final JTextArea digestContent = new JTextArea();
    private String selectedDigest = null;

    OpsDashboard(Path opsDir) {
        super("Ops Dashboard — " + opsDir);
        this.opsDir = opsDir;

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1320, 840);
        setLocationByPlatform(true);
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout());

        add(buildStatusBar(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(UI_FONT);
        tabs.addTab("Status", buildStatusTab());
        tabs.addTab("Queue Board", buildBoardTab());
        tabs.addTab("Schedule", buildScheduleTab());
        tabs.addTab("Digests", buildDigestsTab());
        add(tabs, BorderLayout.CENTER);

        reload();

        // auto-refresh every 5s; read-only so polling is safe.
        javax.swing.Timer t = new javax.swing.Timer(5000, e -> reload());
        t.start();
    }

    // ---------------------------------------------------------------- status bar

    private JComponent buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(new Color(0x1F2937));
        bar.setBorder(new EmptyBorder(8, 14, 8, 14));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 0));
        left.setOpaque(false);
        JLabel title = new JLabel("OPS");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("Segoe UI", Font.BOLD, 15));
        pauseChip.setOpaque(true);
        pauseChip.setBorder(new EmptyBorder(2, 10, 2, 10));
        pauseChip.setFont(new Font("Segoe UI", Font.BOLD, 12));
        countsLabel.setForeground(new Color(0xD1D5DB));
        countsLabel.setFont(MONO);
        left.add(title);
        left.add(pauseChip);
        left.add(countsLabel);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        right.setOpaque(false);
        refreshedLabel.setForeground(MUTED);
        refreshedLabel.setFont(UI_FONT);
        JButton refresh = new JButton("Refresh");
        refresh.setFont(UI_FONT);
        refresh.addActionListener(e -> reload());
        right.add(refreshedLabel);
        right.add(refresh);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    // ---------------------------------------------------------------- board tab

    private JComponent buildBoardTab() {
        JPanel columns = new JPanel();
        columns.setLayout(new GridLayout(1, COLUMNS.length, 8, 0));
        columns.setBackground(BG);
        columns.setBorder(new EmptyBorder(8, 8, 8, 8));

        for (String col : COLUMNS) {
            JPanel column = new JPanel(new BorderLayout());
            column.setBackground(COL_BG);
            column.setBorder(new LineBorder(new Color(0xD1D5DB), 1, true));

            JLabel head = new JLabel(prettyCol(col));
            head.setFont(new Font("Segoe UI", Font.BOLD, 13));
            head.setOpaque(true);
            head.setBackground(statusColor(col));
            head.setForeground(Color.WHITE);
            head.setBorder(new EmptyBorder(7, 10, 7, 10));
            column.add(head, BorderLayout.NORTH);

            JPanel body = new JPanel();
            body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
            body.setBackground(COL_BG);
            columnBodies.put(col, body);

            JScrollPane sc = new JScrollPane(wrapTop(body));
            sc.setBorder(null);
            sc.getVerticalScrollBar().setUnitIncrement(16);
            sc.setBackground(COL_BG);
            column.add(sc, BorderLayout.CENTER);

            columns.add(column);
        }

        JScrollPane boardScroll = new JScrollPane(columns,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        boardScroll.setBorder(null);

        detailPane.setLayout(new BoxLayout(detailPane, BoxLayout.Y_AXIS));
        detailPane.setBackground(PANEL_BG);
        detailPane.setBorder(new EmptyBorder(14, 16, 14, 16));
        showEmptyDetail();
        JScrollPane detailScroll = new JScrollPane(detailPane);
        detailScroll.getVerticalScrollBar().setUnitIncrement(16);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, boardScroll, detailScroll);
        split.setResizeWeight(0.62);
        split.setDividerLocation(470);
        return split;
    }

    private static JComponent wrapTop(JComponent inner) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(COL_BG);
        p.add(inner, BorderLayout.NORTH);
        return p;
    }

    private static String prettyCol(String col) {
        if (col == null || col.isEmpty()) return "";
        return Character.toUpperCase(col.charAt(0)) + col.substring(1);
    }

    private JComponent makeCard(WorkItem item) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(PANEL_BG);
        card.setBorder(new CompoundBorder(
                new CompoundBorder(
                        new EmptyBorder(4, 6, 4, 6),
                        new MatteBorder(0, 4, 0, 0, statusColor(item.column))),
                new EmptyBorder(8, 10, 8, 10)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));

        JLabel title = new JLabel("<html><div style='width:340px'>"
                + escape(item.title()) + "</div></html>");
        title.setFont(new Font("Segoe UI", Font.BOLD, 12));
        title.setForeground(INK);

        StringBuilder meta = new StringBuilder("<html><span style='color:#6B7280'>")
                .append(escape(item.id()));
        if (!item.type().isEmpty()) meta.append(" &middot; ").append(escape(item.type()));
        if (!item.branch().isEmpty()) meta.append("<br>&#8627; ").append(escape(item.branch()));
        meta.append("</span></html>");
        JLabel metaLabel = new JLabel(meta.toString());
        metaLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));

        card.add(title, BorderLayout.NORTH);
        card.add(metaLabel, BorderLayout.SOUTH);

        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent e) {
                selectedItemId = item.id();
                showDetail(item);
            }
        });
        return card;
    }

    // ------------------------------------------------------------- detail render

    private void showEmptyDetail() {
        detailPane.removeAll();
        JLabel l = new JLabel("Select a card to view its details.");
        l.setForeground(MUTED);
        l.setFont(UI_FONT);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        detailPane.add(l);
        detailPane.revalidate();
        detailPane.repaint();
    }

    private void showDetail(WorkItem item) {
        detailPane.removeAll();

        JLabel title = new JLabel("<html><div style='width:1100px'>"
                + escape(item.title()) + "</div></html>");
        title.setFont(new Font("Segoe UI", Font.BOLD, 17));
        title.setForeground(INK);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        detailPane.add(title);
        detailPane.add(Box.createVerticalStrut(6));

        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.setOpaque(false);
        chips.setAlignmentX(Component.LEFT_ALIGNMENT);
        chips.add(chip(prettyCol(item.column), statusColor(item.column)));
        addMetaChip(chips, "id", item.id());
        addMetaChip(chips, "type", item.type());
        addMetaChip(chips, "branch", item.branch());
        addMetaChip(chips, "updated", item.fm.getOrDefault("updated", ""));
        if ("true".equalsIgnoreCase(item.fm.getOrDefault("override", "")))
            chips.add(chip("override", new Color(0x9333EA)));
        chips.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        detailPane.add(chips);
        detailPane.add(Box.createVerticalStrut(10));

        String[] order = {"raw prompt", "refined", "execution plan", "from claude", "from peter"};
        Set<String> shown = new HashSet<>();
        for (String key : order) {
            if (item.sections.containsKey(key)) {
                addSection(prettyCol(key), item.sections.get(key));
                shown.add(key);
            }
        }
        // any extra sections not in the canonical list
        for (Map.Entry<String, String> e : item.sections.entrySet()) {
            if (!shown.contains(e.getKey())) addSection(e.getKey(), e.getValue());
        }

        detailPane.revalidate();
        detailPane.repaint();
        detailPane.scrollRectToVisible(new Rectangle(0, 0, 1, 1));
    }

    private void addSection(String label, String body) {
        JLabel l = new JLabel(label.toUpperCase());
        l.setFont(new Font("Segoe UI", Font.BOLD, 12));
        l.setForeground(statusColorForLabel(label));
        l.setBorder(new EmptyBorder(8, 0, 4, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        detailPane.add(l);

        String text = body.strip();
        if (text.isEmpty()) text = "—";
        JTextArea ta = new JTextArea(text);
        ta.setEditable(false);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        ta.setFont(MONO);
        ta.setForeground(INK);
        ta.setBackground(new Color(0xF9FAFB));
        ta.setBorder(new CompoundBorder(
                new LineBorder(new Color(0xE5E7EB), 1),
                new EmptyBorder(8, 10, 8, 10)));
        ta.setAlignmentX(Component.LEFT_ALIGNMENT);
        ta.setCaretPosition(0);
        detailPane.add(ta);
    }

    private static Color statusColorForLabel(String label) {
        String l = label.toLowerCase();
        if (l.contains("peter")) return new Color(0x9333EA);
        if (l.contains("claude")) return new Color(0x2563EB);
        return new Color(0x374151);
    }

    private void addMetaChip(JPanel parent, String k, String v) {
        if (v == null || v.isBlank()) return;
        parent.add(chip(k + ": " + v, new Color(0x9CA3AF)));
    }

    private static JLabel chip(String text, Color color) {
        JLabel chip = new JLabel(text);
        chip.setOpaque(true);
        chip.setBackground(color);
        chip.setForeground(Color.WHITE);
        chip.setFont(new Font("Segoe UI", Font.BOLD, 11));
        chip.setBorder(new EmptyBorder(2, 9, 2, 9));
        return chip;
    }

    // ----------------------------------------------------------------- status tab

    private JComponent buildStatusTab() {
        statusContent.setLayout(new BoxLayout(statusContent, BoxLayout.Y_AXIS));
        statusContent.setBackground(PANEL_BG);
        statusContent.setBorder(new EmptyBorder(16, 20, 16, 20));
        JScrollPane sc = new JScrollPane(statusContent);
        sc.getVerticalScrollBar().setUnitIncrement(16);
        sc.setBorder(null);
        return sc;
    }

    private void renderStatus(OpsData d) {
        statusContent.removeAll();
        Instant now = Instant.now();

        // ---- Process-queue (Path B) -------------------------------------------
        statusSection("Process-queue  (Path B — the queue drainer)");
        int inbox = d.byColumn.getOrDefault("inbox", List.of()).size();
        int blocked = d.byColumn.getOrDefault("blocked", List.of()).size();

        if (d.lockExists) {
            long age = d.lockHeartbeat != null ? Duration.between(d.lockHeartbeat, now).getSeconds() : -1;
            if (age >= 0 && age <= 180) {
                statusLine(GREEN, "RUNNING — actively processing",
                        "A wave holds the lock and is beating (heartbeat " + ago(age) + ").");
            } else if (age >= 0 && age <= 3600) {
                statusLine(AMBER, "RUNNING — heartbeat aging",
                        "Lock held but last heartbeat was " + ago(age) + " — either on a long task or stalling.");
            } else if (age > 3600) {
                statusLine(RED, "STALE LOCK — holder looks dead",
                        "Heartbeat " + ago(age) + " old. The next invocation (or the watchdog) will take over the lock.");
            } else {
                statusLine(AMBER, "LOCK PRESENT — heartbeat unreadable", "queue.lock exists but its heartbeat couldn't be parsed.");
            }
            kv("lock started", isoLocal(d.lockStarted) + "  (" + (d.lockStarted != null ? ago(Duration.between(d.lockStarted, now).getSeconds()) + " ago" : "?") + ")");
            kv("lock heartbeat", isoLocal(d.lockHeartbeat));
            kv("lock token", d.lockToken == null ? "—" : d.lockToken);
        } else {
            statusLine(GRAY, "IDLE — no active wave",
                    "No queue.lock. Between waves: either waiting for the next self-rearm, or the session is down.");
            kv("next cycle", "self-rearm cadence ~20 min (in-memory ScheduleWakeup — not tracked on disk), "
                    + "or immediately when a new /propose touches ops/wakeup");
        }
        if (d.lastCompletedId != null)
            kv("most recent completed", d.lastCompletedId + "   (" + d.lastCompletedWhen + ")");
        kv("queue", "inbox " + inbox + "   ·   blocked " + blocked
                + "   ·   completed " + d.byColumn.getOrDefault("completed", List.of()).size());
        if (inbox > 0 && !d.lockExists)
            kv("note", inbox + " inbox item(s) waiting — will be drained on the next wave.");

        // ---- Pause / STUCK latches --------------------------------------------
        statusSection("Latches");
        if (d.pausedAll) statusLine(RED, "PAUSED-ALL", "Everything is paused (ops/PAUSED-ALL present).");
        else if (d.paused) statusLine(AMBER, "PAUSED", "Scheduled tasks skipped (ops/PAUSED present); queue work still runs.");
        else statusLine(GREEN, "Not paused", "No PAUSED / PAUSED-ALL sentinel.");
        if (d.stuckExists) statusLine(RED, "STUCK latch set", "ops/STUCK exists — process-queue returns immediately until Peter clears it.");

        // ---- Scheduler (Path A) ------------------------------------------------
        statusSection("Scheduler  (Path A — run-schedule heartbeat)");
        if (d.schedHeartbeat.isEmpty()) {
            statusLine(GRAY, "No heartbeat file", "ops/heartbeat not found.");
        } else {
            String nextWake = d.schedHeartbeat.getOrDefault("next_wakeup", "");
            String armed = d.schedHeartbeat.getOrDefault("monitor_armed", "");
            boolean down = nextWake.toLowerCase().contains("none") || "false".equalsIgnoreCase(armed);
            if (down) statusLine(AMBER, "Scheduler loop not armed",
                    "run-schedule isn't polling. Time-based tasks won't fire until it's restarted (process-queue still self-runs).");
            else statusLine(GREEN, "Scheduler armed", "run-schedule is polling for due scheduled tasks.");
            kv("last poll", d.schedHeartbeat.getOrDefault("last_poll", "—"));
            kv("next wakeup", nextWake.isEmpty() ? "—" : nextWake);
            kv("monitor armed", armed.isEmpty() ? "—" : armed);
            kv("paused", d.schedHeartbeat.getOrDefault("paused", "—"));
        }

        // ---- Watchdog ----------------------------------------------------------
        statusSection("Watchdog  (scripts/parent.ps1 sidecar)");
        kv("last log line", d.parentLast == null ? "(no ops/parent.log)" : d.parentLast);
        if (d.lastWakeup != null) kv("last wakeup signal", d.lastWakeup);

        // ---- Local services ----------------------------------------------------
        statusSection("Local dev services");
        serviceLine(d.frontendUp, "Frontend  (Vite dev server)", "http://localhost:3000");
        serviceLine(d.backendUp,  "Backend API  (Express)",       "http://localhost:3001");
        serviceLine(d.dbUp,       "PostgreSQL",                    "localhost:5432");

        statusContent.add(Box.createVerticalStrut(8));
        JLabel foot = new JLabel("Auto-refreshes every 5s. Read-only — nothing here writes to ops/.");
        foot.setForeground(MUTED);
        foot.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        foot.setAlignmentX(Component.LEFT_ALIGNMENT);
        statusContent.add(foot);

        statusContent.revalidate();
        statusContent.repaint();
    }

    // status-tab rendering helpers
    static final Color GREEN = new Color(0x16A34A), RED = new Color(0xDC2626),
                       AMBER = new Color(0xD97706), GRAY = new Color(0x9CA3AF);

    private void statusSection(String title) {
        JLabel l = new JLabel(title.toUpperCase());
        l.setFont(new Font("Segoe UI", Font.BOLD, 12));
        l.setForeground(new Color(0x374151));
        l.setBorder(new EmptyBorder(16, 0, 6, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        JSeparator sep = new JSeparator();
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        sep.setAlignmentX(Component.LEFT_ALIGNMENT);
        statusContent.add(l);
        statusContent.add(sep);
        statusContent.add(Box.createVerticalStrut(6));
    }

    private void statusLine(Color dot, String headline, String detail) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        row.add(new Dot(dot));
        JLabel h = new JLabel(headline);
        h.setFont(new Font("Segoe UI", Font.BOLD, 14));
        h.setForeground(INK);
        row.add(h);
        statusContent.add(row);
        if (detail != null && !detail.isEmpty()) {
            JLabel dlabel = new JLabel("<html><div style='width:1100px'>" + escape(detail) + "</div></html>");
            dlabel.setFont(UI_FONT);
            dlabel.setForeground(MUTED);
            dlabel.setBorder(new EmptyBorder(0, 26, 4, 0));
            dlabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            statusContent.add(dlabel);
        }
    }

    private void serviceLine(boolean up, String name, String addr) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        row.add(new Dot(up ? GREEN : RED));
        JLabel h = new JLabel(name);
        h.setFont(new Font("Segoe UI", Font.BOLD, 13));
        h.setForeground(INK);
        JLabel s = new JLabel((up ? "UP" : "DOWN") + "  —  " + addr);
        s.setFont(UI_FONT);
        s.setForeground(up ? GREEN : RED);
        row.add(h);
        row.add(s);
        statusContent.add(row);
    }

    private void kv(String k, String v) {
        JLabel l = new JLabel("<html><span style='color:#6B7280'>" + escape(k) + ":</span> <span style='color:#111827'>"
                + escape(v) + "</span></html>");
        l.setFont(UI_FONT);
        l.setBorder(new EmptyBorder(1, 26, 1, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        statusContent.add(l);
    }

    private static String ago(long seconds) {
        if (seconds < 0) return "?";
        if (seconds < 90) return seconds + "s";
        long m = seconds / 60;
        if (m < 90) return m + "m";
        return (m / 60) + "h " + (m % 60) + "m";
    }

    private static String isoLocal(Instant i) {
        return i == null ? "—" : i.toString();
    }

    /** A small filled circle used as a status indicator. */
    static class Dot extends JComponent {
        private final Color c;
        Dot(Color c) { this.c = c; setPreferredSize(new Dimension(14, 14)); }
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(c);
            g2.fillOval(1, 1, 12, 12);
            g2.dispose();
        }
    }

    // --------------------------------------------------------------- schedule tab

    private JComponent buildScheduleTab() {
        scheduleModel = new DefaultTableModel(
                new Object[]{"Task", "Cadence", "Last run", "Enabled", "Running"}, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        scheduleTable = new JTable(scheduleModel);
        scheduleTable.setFont(UI_FONT);
        scheduleTable.setRowHeight(26);
        scheduleTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        scheduleTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        scheduleTable.getColumnModel().getColumn(0).setPreferredWidth(180);
        scheduleTable.getColumnModel().getColumn(2).setPreferredWidth(200);
        scheduleTable.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int row = scheduleTable.getSelectedRow();
            if (row >= 0 && row < scheduleTasks.size()) {
                ScheduleTask t = scheduleTasks.get(row);
                StringBuilder sb = new StringBuilder();
                sb.append("command:\n").append(t.fields.getOrDefault("command", "—")).append("\n");
                for (String k : new String[]{"cron", "running_task", "running_since"}) {
                    if (t.fields.containsKey(k))
                        sb.append("\n").append(k).append(": ").append(t.fields.get(k));
                }
                scheduleCommand.setText(sb.toString());
                scheduleCommand.setCaretPosition(0);
            }
        });

        scheduleCommand.setEditable(false);
        scheduleCommand.setLineWrap(true);
        scheduleCommand.setWrapStyleWord(true);
        scheduleCommand.setFont(MONO);
        scheduleCommand.setBorder(new EmptyBorder(10, 12, 10, 12));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(scheduleTable),
                new JScrollPane(scheduleCommand));
        split.setResizeWeight(0.6);
        split.setDividerLocation(420);
        return split;
    }

    // ---------------------------------------------------------------- digests tab

    private JComponent buildDigestsTab() {
        digestList = new JList<>(digestListModel);
        digestList.setFont(UI_FONT);
        digestList.setFixedCellHeight(24);
        digestList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        digestList.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            String name = digestList.getSelectedValue();
            if (name != null) {
                selectedDigest = name;
                digestContent.setText(readFileSafe(opsDir.resolve("digest").resolve(name)));
                digestContent.setCaretPosition(0);
            }
        });

        digestContent.setEditable(false);
        digestContent.setFont(MONO);
        digestContent.setBorder(new EmptyBorder(10, 12, 10, 12));

        JScrollPane listScroll = new JScrollPane(digestList);
        listScroll.setPreferredSize(new Dimension(220, 10));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                listScroll, new JScrollPane(digestContent));
        split.setDividerLocation(220);
        return split;
    }

    // ------------------------------------------------------------------- reload

    private void reload() {
        // Load off the EDT — the status tab does socket probes that can block briefly.
        new SwingWorker<OpsData, Void>() {
            protected OpsData doInBackground() { return OpsData.load(opsDir); }
            protected void done() {
                OpsData data;
                try { data = get(); }
                catch (Exception ex) { refreshedLabel.setText("load error: " + ex.getMessage()); return; }
                apply(data);
            }
        }.execute();
    }

    private void apply(OpsData data) {
        // status bar
        boolean pausedAll = data.pausedAll, paused = data.paused;
        if (pausedAll) {
            pauseChip.setText("PAUSED-ALL");
            pauseChip.setBackground(new Color(0xDC2626));
        } else if (paused) {
            pauseChip.setText("PAUSED (sched)");
            pauseChip.setBackground(new Color(0xD97706));
        } else {
            pauseChip.setText("running");
            pauseChip.setBackground(new Color(0x16A34A));
        }
        pauseChip.setForeground(Color.WHITE);

        StringBuilder counts = new StringBuilder();
        for (String col : COLUMNS) {
            List<WorkItem> items = data.byColumn.getOrDefault(col, List.of());
            if (counts.length() > 0) counts.append("   ");
            counts.append(col).append(" ").append(items.size());
        }
        countsLabel.setText(counts.toString());
        refreshedLabel.setText("updated " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));

        // board
        itemsById.clear();
        for (String col : COLUMNS) {
            JPanel body = columnBodies.get(col);
            body.removeAll();
            List<WorkItem> items = data.byColumn.getOrDefault(col, List.of());
            for (WorkItem item : items) {
                itemsById.put(item.id(), item);
                body.add(makeCard(item));
            }
            if (items.isEmpty()) {
                JLabel empty = new JLabel("  (empty)");
                empty.setForeground(MUTED);
                empty.setFont(UI_FONT);
                empty.setAlignmentX(Component.LEFT_ALIGNMENT);
                empty.setBorder(new EmptyBorder(8, 4, 8, 4));
                body.add(empty);
            }
            body.revalidate();
            body.repaint();
        }
        // restore detail selection
        if (selectedItemId != null && itemsById.containsKey(selectedItemId)) {
            showDetail(itemsById.get(selectedItemId));
        } else if (selectedItemId != null) {
            showEmptyDetail();
        }

        // schedule
        scheduleTasks = data.schedule;
        int selRow = scheduleTable.getSelectedRow();
        scheduleModel.setRowCount(0);
        for (ScheduleTask t : scheduleTasks) {
            String running = t.fields.containsKey("running_task")
                    ? "▶ " + t.fields.get("running_task") : "";
            scheduleModel.addRow(new Object[]{
                    t.name,
                    t.fields.getOrDefault("cadence", ""),
                    t.fields.getOrDefault("last_run", ""),
                    t.fields.getOrDefault("enabled", ""),
                    running});
        }
        if (selRow >= 0 && selRow < scheduleModel.getRowCount())
            scheduleTable.setRowSelectionInterval(selRow, selRow);

        // digests
        Set<String> existing = new HashSet<>();
        for (int i = 0; i < digestListModel.size(); i++) existing.add(digestListModel.get(i));
        if (!existing.equals(new HashSet<>(data.digests))) {
            digestListModel.clear();
            for (String d : data.digests) digestListModel.addElement(d);
            if (selectedDigest != null && data.digests.contains(selectedDigest))
                digestList.setSelectedValue(selectedDigest, true);
        }

        renderStatus(data);
    }

    // ------------------------------------------------------------------- helpers

    static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    static String readFileSafe(Path p) {
        try {
            return Files.readString(p, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "(could not read " + p.getFileName() + ": " + e.getMessage() + ")";
        }
    }

    // ---------------------------------------------------------------------- main

    public static void main(String[] args) {
        Path ops = resolveOpsDir(args);
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> new OpsDashboard(ops).setVisible(true));
    }

    static Path resolveOpsDir(String[] args) {
        if (args.length > 0) {
            Path p = Paths.get(args[0]);
            if (Files.isDirectory(p)) return p.toAbsolutePath().normalize();
        }
        String prop = System.getProperty("ops.dir");
        if (prop != null) {
            Path p = Paths.get(prop);
            if (Files.isDirectory(p)) return p.toAbsolutePath().normalize();
        }
        // walk up from cwd looking for a dir containing queue/
        Path cur = Paths.get("").toAbsolutePath();
        for (int i = 0; i < 6 && cur != null; i++) {
            if (Files.isDirectory(cur.resolve("queue"))) return cur;
            Path ops = cur.resolve("ops");
            if (Files.isDirectory(ops.resolve("queue"))) return ops;
            cur = cur.getParent();
        }
        return Paths.get("C:\\dev\\mens-health\\ops");
    }
}

// =========================================================================== //
//                                  models                                     //
// =========================================================================== //

/** Snapshot of everything the dashboard shows. */
class OpsData {
    Map<String, List<WorkItem>> byColumn = new LinkedHashMap<>();
    List<ScheduleTask> schedule = new ArrayList<>();
    List<String> digests = new ArrayList<>();
    boolean paused, pausedAll;

    // status-tab fields
    boolean lockExists;
    Instant lockStarted, lockHeartbeat;
    String lockToken;
    Map<String, String> schedHeartbeat = new LinkedHashMap<>();
    boolean stuckExists;
    String parentLast;        // last line of ops/parent.log
    String lastWakeup;        // last line of ops/wakeup
    String lastCompletedId, lastCompletedWhen;
    boolean frontendUp, backendUp, dbUp;

    static OpsData load(Path opsDir) {
        OpsData d = new OpsData();
        Path queue = opsDir.resolve("queue");
        for (String col : OpsDashboard.COLUMNS) {
            List<WorkItem> items = new ArrayList<>();
            Path dir = queue.resolve(col);
            if (Files.isDirectory(dir)) {
                try (Stream<Path> s = Files.list(dir)) {
                    items = s.filter(p -> p.toString().endsWith(".md"))
                            .map(p -> WorkItem.parse(p, col))
                            .filter(Objects::nonNull)
                            .sorted(Comparator.comparing((WorkItem w) ->
                                    w.fm.getOrDefault("updated",
                                            w.fm.getOrDefault("created", ""))).reversed())
                            .collect(Collectors.toList());
                } catch (IOException ignored) {}
            }
            d.byColumn.put(col, items);
        }

        Path sched = opsDir.resolve("schedule.md");
        if (Files.isRegularFile(sched)) d.schedule = ScheduleTask.parseAll(sched);

        Path digestDir = opsDir.resolve("digest");
        if (Files.isDirectory(digestDir)) {
            try (Stream<Path> s = Files.list(digestDir)) {
                d.digests = s.filter(p -> p.toString().endsWith(".md"))
                        .map(p -> p.getFileName().toString())
                        .sorted(Comparator.reverseOrder())
                        .collect(Collectors.toList());
            } catch (IOException ignored) {}
        }

        d.paused = Files.exists(opsDir.resolve("PAUSED"));
        d.pausedAll = Files.exists(opsDir.resolve("PAUSED-ALL"));
        d.stuckExists = Files.exists(opsDir.resolve("STUCK"));

        // queue.lock — process-queue's single-instance guard (present only mid-wave)
        Path lock = opsDir.resolve("queue.lock");
        if (Files.isRegularFile(lock)) {
            d.lockExists = true;
            Map<String, String> lf = parseKv(OpsDashboard.readFileSafe(lock));
            d.lockStarted = parseInstant(lf.get("started"));
            d.lockHeartbeat = parseInstant(lf.get("heartbeat"));
            d.lockToken = lf.get("token");
        }

        // scheduler heartbeat (run-schedule)
        Path hb = opsDir.resolve("heartbeat");
        if (Files.isRegularFile(hb)) d.schedHeartbeat = parseKv(OpsDashboard.readFileSafe(hb));

        d.parentLast = lastLine(opsDir.resolve("parent.log"));
        d.lastWakeup = lastLine(opsDir.resolve("wakeup"));

        List<WorkItem> completed = d.byColumn.getOrDefault("completed", List.of());
        if (!completed.isEmpty()) {
            WorkItem w = completed.get(0); // already sorted newest-first
            d.lastCompletedId = w.id();
            d.lastCompletedWhen = w.fm.getOrDefault("updated", w.fm.getOrDefault("created", "?"));
        }

        // local dev services — quick TCP probes
        d.frontendUp = portOpen(3000);
        d.backendUp  = portOpen(3001);
        d.dbUp       = portOpen(5432);
        return d;
    }

    static Map<String, String> parseKv(String text) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String line : text.split("\n")) {
            int c = line.indexOf(':');
            if (c > 0) {
                String k = line.substring(0, c).trim();
                String v = line.substring(c + 1).trim();
                if (!k.isEmpty()) m.put(k, v);
            }
        }
        return m;
    }

    static Instant parseInstant(String s) {
        if (s == null || s.isBlank()) return null;
        try { return Instant.parse(s.trim()); } catch (Exception e) { return null; }
    }

    static String lastLine(Path p) {
        if (!Files.isRegularFile(p)) return null;
        try {
            List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
            for (int i = lines.size() - 1; i >= 0; i--)
                if (!lines.get(i).isBlank()) return lines.get(i).trim();
        } catch (IOException ignored) {}
        return null;
    }

    static boolean portOpen(int port) {
        // Try both loopback families — a dev server bound to IPv6-only (::1,
        // as Vite does) won't answer on 127.0.0.1, and vice-versa.
        for (String host : new String[]{"127.0.0.1", "::1"}) {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(host, port), 250);
                return true;
            } catch (Exception ignored) {}
        }
        return false;
    }
}

/** A single work item parsed from a queue markdown file. */
class WorkItem {
    final String column;
    final Map<String, String> fm;        // frontmatter
    final Map<String, String> sections;  // body sections keyed by "## name"

    WorkItem(String column, Map<String, String> fm, Map<String, String> sections) {
        this.column = column;
        this.fm = fm;
        this.sections = sections;
    }

    String id()     { return fm.getOrDefault("id", "(no id)"); }
    String title()  { return fm.getOrDefault("title", id()); }
    String type()   { return fm.getOrDefault("type", ""); }
    String branch() { return fm.getOrDefault("branch", ""); }

    static WorkItem parse(Path file, String column) {
        String raw = OpsDashboard.readFileSafe(file);
        Map<String, String> fm = new LinkedHashMap<>();
        Map<String, String> sections = new LinkedHashMap<>();

        String body = raw;
        // frontmatter between first two --- lines
        if (raw.startsWith("---")) {
            int end = raw.indexOf("\n---", 3);
            if (end >= 0) {
                String front = raw.substring(3, end);
                for (String line : front.split("\n")) {
                    int colon = line.indexOf(':');
                    if (colon > 0) {
                        String k = line.substring(0, colon).trim();
                        String v = line.substring(colon + 1).trim();
                        if (!k.isEmpty()) fm.put(k, v);
                    }
                }
                int after = raw.indexOf('\n', end + 1);
                body = after >= 0 ? raw.substring(after + 1) : "";
            }
        }
        // if no id was set, fall back to the filename
        if (!fm.containsKey("id")) {
            String fn = file.getFileName().toString();
            fm.put("id", fn.endsWith(".md") ? fn.substring(0, fn.length() - 3) : fn);
        }

        // split body on "## " headers
        String currentKey = null;
        StringBuilder buf = new StringBuilder();
        for (String line : body.split("\n", -1)) {
            if (line.startsWith("## ")) {
                if (currentKey != null) sections.put(currentKey, buf.toString().strip());
                currentKey = line.substring(3).trim();
                buf.setLength(0);
            } else if (currentKey != null) {
                buf.append(line).append("\n");
            }
        }
        if (currentKey != null) sections.put(currentKey, buf.toString().strip());

        return new WorkItem(column, fm, sections);
    }
}

/** A scheduled task parsed from a "### name" block in schedule.md. */
class ScheduleTask {
    final String name;
    final Map<String, String> fields = new LinkedHashMap<>();

    ScheduleTask(String name) { this.name = name; }

    static List<ScheduleTask> parseAll(Path file) {
        String raw = OpsDashboard.readFileSafe(file);
        List<ScheduleTask> out = new ArrayList<>();
        ScheduleTask cur = null;
        for (String line : raw.split("\n", -1)) {
            String t = line.strip();
            if (t.startsWith("### ")) {
                if (cur != null && isRealTask(cur)) out.add(cur);
                cur = new ScheduleTask(t.substring(4).trim());
            } else if (t.startsWith("## ")) {
                // a higher-level section ends any task block
                if (cur != null && isRealTask(cur)) out.add(cur);
                cur = null;
            } else if (cur != null && t.startsWith("- **")) {
                // "- **field**: value"
                int closeStars = t.indexOf("**:", 4);
                if (closeStars > 0) {
                    String k = t.substring(4, closeStars).trim();
                    String v = t.substring(closeStars + 3).trim();
                    cur.fields.put(k, v);
                }
            }
        }
        if (cur != null && isRealTask(cur)) out.add(cur);
        return out;
    }

    private static boolean isRealTask(ScheduleTask t) {
        return t.fields.containsKey("cadence") || t.fields.containsKey("command");
    }
}
