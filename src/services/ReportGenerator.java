package services;

import model.IncidentStatus;
import model.PriorityLevel;
import model.RescueIncident;
import model.RescueTeam;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the rescue report (UC06) from a snapshot of incidents and teams.
 * The report only reads the data and never changes it.
 */
public class ReportGenerator {

    private static final String LINE = "-".repeat(90);

    private final List<RescueIncident> completed = new ArrayList<>();
    private final List<RescueIncident> active = new ArrayList<>();
    private final List<RescueIncident> pending = new ArrayList<>();
    private final Map<PriorityLevel, Integer> priorityCount = new EnumMap<>(PriorityLevel.class);
    private final List<RescueTeam> teams;
    private final String filterText;
    private final LocalDateTime generatedAt;

    /**
     * @param statusFilter   only include this status, or null for all (Filter Report, UC06 line 5a)
     * @param priorityFilter only include this priority, or null for all
     */
    public ReportGenerator(List<RescueIncident> incidents, List<RescueTeam> teams,
                           IncidentStatus statusFilter, PriorityLevel priorityFilter) {
        this.teams = List.copyOf(teams);
        this.generatedAt = LocalDateTime.now().withNano(0);
        this.filterText = describeFilter(statusFilter, priorityFilter);

        for (PriorityLevel level : PriorityLevel.values()) {
            priorityCount.put(level, 0);
        }
        for (RescueIncident incident : incidents) {
            if (statusFilter != null && incident.getStatus() != statusFilter) {
                continue;
            }
            if (priorityFilter != null && incident.getPriorityLevel() != priorityFilter) {
                continue;
            }
            switch (incident.getStatus()) {
                case COMPLETED -> completed.add(incident);
                case ASSIGNED, IN_PROGRESS -> active.add(incident);
                case PENDING_ASSIGNMENT -> pending.add(incident);
            }
            if (incident.getPriorityLevel() != null) {
                priorityCount.merge(incident.getPriorityLevel(), 1, Integer::sum);
            }
        }
    }

    public int getTotal() {
        return completed.size() + active.size() + pending.size();
    }

    public int getCompletedCount() {
        return completed.size();
    }

    public int getActiveCount() {
        return active.size();
    }

    public int getPendingCount() {
        return pending.size();
    }

    /**
     * The formatted report shown on the console.
     */
    public String toText() {
        StringBuilder sb = new StringBuilder();
        sb.append(LINE).append('\n');
        sb.append("RESCUE REPORT   generated ").append(generatedAt).append('\n');
        sb.append("Filter: ").append(filterText).append('\n');
        sb.append(LINE).append('\n');

        sb.append(String.format("Total incidents: %d   Completed: %d   Active: %d   Pending: %d%n",
                getTotal(), completed.size(), active.size(), pending.size()));
        sb.append("By priority:    ");
        for (PriorityLevel level : PriorityLevel.values()) {
            sb.append(String.format("%s: %d   ", level, priorityCount.get(level)));
        }
        sb.append('\n');

        appendSection(sb, "COMPLETED", completed);
        appendSection(sb, "ACTIVE (Assigned / In Progress)", active);
        appendSection(sb, "PENDING ASSIGNMENT", pending);

        sb.append('\n').append("TEAM WORKLOADS").append('\n').append(LINE).append('\n');
        if (teams.isEmpty()) {
            sb.append("  No teams registered\n");
        }
        for (RescueTeam team : teams) {
            sb.append(String.format("  %-8s %-12s workload %d/%d%n", team.getTeamId(), team.getStatus(),
                    team.getCurrentWorkload(), team.getMaxSimultaneousIncidents()));
        }
        sb.append(LINE);
        return sb.toString();
    }

    /**
     * The same report as CSV lines, for rescue_report.csv.
     */
    public List<String> toCsvLines() {
        List<String> lines = new ArrayList<>();
        lines.add("generatedAt," + generatedAt);
        lines.add("filter," + filterText);
        lines.add("section,incidentId,animalType,condition,location,priorityScore,priorityLevel,status,"
                + "assignedTeam,lastUpdate");
        addCsvRows(lines, "Completed", completed);
        addCsvRows(lines, "Active", active);
        addCsvRows(lines, "Pending", pending);
        lines.add("");
        lines.add("summary,total," + getTotal());
        lines.add("summary,completed," + completed.size());
        lines.add("summary,active," + active.size());
        lines.add("summary,pending," + pending.size());
        for (PriorityLevel level : PriorityLevel.values()) {
            lines.add("priority," + level + "," + priorityCount.get(level));
        }
        lines.add("");
        lines.add("teamId,status,currentWorkload,maxSimultaneousIncidents");
        for (RescueTeam team : teams) {
            lines.add(team.getTeamId() + "," + team.getStatus() + "," + team.getCurrentWorkload() + ","
                    + team.getMaxSimultaneousIncidents());
        }
        return lines;
    }

    private void appendSection(StringBuilder sb, String title, List<RescueIncident> list) {
        sb.append('\n').append(title).append(" (").append(list.size()).append(")\n").append(LINE).append('\n');
        if (list.isEmpty()) {
            sb.append("  None\n");
            return;
        }
        for (RescueIncident incident : list) {
            sb.append(String.format("  %-8s %-8s %-10s %-24s %-9s %-19s %s%n",
                    incident.getIncidentId(),
                    incident.getAnimal().getTypeName(),
                    incident.getCondition(),
                    shorten(incident.getLocation(), 24),
                    incident.getPriorityLevel(),
                    incident.getStatus(),
                    incident.getAssignedTeam() == null ? "-" : incident.getAssignedTeam().getTeamId()));
        }
    }

    private void addCsvRows(List<String> lines, String section, List<RescueIncident> list) {
        for (RescueIncident incident : list) {
            lines.add(String.join(",",
                    section,
                    incident.getIncidentId(),
                    incident.getAnimal().getTypeName(),
                    incident.getCondition().name(),
                    "\"" + incident.getLocation().replace("\"", "\"\"") + "\"",
                    String.valueOf(incident.getPriorityScore()),
                    String.valueOf(incident.getPriorityLevel()),
                    incident.getStatus().name(),
                    incident.getAssignedTeam() == null ? "" : incident.getAssignedTeam().getTeamId(),
                    incident.getLastUpdate().withNano(0).toString()));
        }
    }

    private static String describeFilter(IncidentStatus status, PriorityLevel priority) {
        if (status == null && priority == null) {
            return "none";
        }
        List<String> parts = new ArrayList<>();
        if (status != null) {
            parts.add("status = " + status);
        }
        if (priority != null) {
            parts.add("priority = " + priority);
        }
        return String.join(" and ", parts);
    }

    private static String shorten(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
