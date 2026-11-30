package util;

import exception.InvalidAnimalTypeException;
import exception.InvalidCsvDataException;
import model.Animal;
import model.AnimalCategory;
import model.AnimalCondition;
import model.Equipment;
import model.IncidentStatus;
import model.RescueIncident;
import model.RescueTeam;
import model.Skill;
import model.TeamStatus;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Reads and writes the incident, team and report CSV files.
 * Lists inside a field (e.g. members) are separated with ";".
 * All methods are synchronized so two threads never write the same file at once.
 */
public class FileManager {

    public static final String INCIDENT_HEADER = "incidentId,animalType,condition,location,locationRisk,"
            + "numberOfAnimals,immediateDanger,specialRequirements,reporterContact,priorityScore,"
            + "priorityLevel,status,assignedTeamId,lastUpdate";
    public static final String TEAM_HEADER = "teamId,teamMembers,animalCategories,rescueSkills,equipment,"
            + "maxSimultaneousIncidents,status,currentWorkload";

    private static final int INCIDENT_COLUMNS = 14;
    private static final int TEAM_COLUMNS = 8;

    private final Path incidentFile;
    private final Path teamFile;
    private final Path reportFile;

    public FileManager(String dataFolder) {
        Path folder = Path.of(dataFolder);
        this.incidentFile = folder.resolve("incidents.csv");
        this.teamFile = folder.resolve("teams.csv");
        this.reportFile = folder.resolve("rescue_report.csv");
    }

    // ---------------------------------------------------------------- teams

    /**
     * Loads all teams. Rows with invalid data are skipped and described in the warnings list.
     */
    public synchronized List<TeamRecord> loadTeams(List<String> warnings) throws IOException {
        List<TeamRecord> teams = new ArrayList<>();
        List<String> lines = readDataLines(teamFile, TEAM_HEADER);
        for (int i = 0; i < lines.size(); i++) {
            try {
                teams.add(parseTeam(lines.get(i), i + 2));
            } catch (InvalidCsvDataException e) {
                warnings.add(e.getMessage());
            }
        }
        if (teams.size() < lines.size()) {
            warnings.add(backup(teamFile));
        }
        return teams;
    }

    public synchronized void appendTeam(RescueTeam team) throws IOException {
        appendLine(teamFile, TEAM_HEADER, formatTeam(team));
    }

    public synchronized void saveTeams(Collection<RescueTeam> teams) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(TEAM_HEADER);
        for (RescueTeam team : teams) {
            lines.add(formatTeam(team));
        }
        writeLines(teamFile, lines);
    }

    TeamRecord parseTeam(String line, int lineNumber) throws InvalidCsvDataException {
        List<String> f = splitLine(line);
        if (f.size() != TEAM_COLUMNS) {
            throw new InvalidCsvDataException(error(teamFile, lineNumber,
                    "expected " + TEAM_COLUMNS + " columns but found " + f.size()));
        }
        try {
            RescueTeam team = new RescueTeam(
                    f.get(0).trim(),
                    splitList(f.get(1)),
                    parseEnumList(AnimalCategory.class, f.get(2)),
                    parseEnumList(Skill.class, f.get(3)),
                    parseEnumList(Equipment.class, f.get(4)),
                    Integer.parseInt(f.get(5).trim()));
            TeamStatus status = TeamStatus.valueOf(f.get(6).trim().toUpperCase());
            return new TeamRecord(team, status);
        } catch (IllegalArgumentException e) {
            // also catches NumberFormatException and unknown enum values
            throw new InvalidCsvDataException(error(teamFile, lineNumber, e.getMessage()));
        }
    }

    private String formatTeam(RescueTeam team) {
        return String.join(",",
                escape(team.getTeamId()),
                escape(String.join(";", team.getTeamMembers())),
                joinEnums(team.getAnimalCategories()),
                joinEnums(team.getRescueSkills()),
                joinEnums(team.getEquipment()),
                String.valueOf(team.getMaxSimultaneousIncidents()),
                team.getStatus().name(),
                String.valueOf(team.getCurrentWorkload()));
    }

    // ------------------------------------------------------------ incidents

    /**
     * Loads all incidents. Rows with invalid data are skipped and described in the warnings list.
     */
    public synchronized List<IncidentRecord> loadIncidents(List<String> warnings) throws IOException {
        List<IncidentRecord> incidents = new ArrayList<>();
        List<String> lines = readDataLines(incidentFile, INCIDENT_HEADER);
        for (int i = 0; i < lines.size(); i++) {
            try {
                incidents.add(parseIncident(lines.get(i), i + 2));
            } catch (InvalidCsvDataException e) {
                warnings.add(e.getMessage());
            }
        }
        if (incidents.size() < lines.size()) {
            warnings.add(backup(incidentFile));
        }
        return incidents;
    }

    public synchronized void appendIncident(RescueIncident incident) throws IOException {
        appendLine(incidentFile, INCIDENT_HEADER, formatIncident(incident));
    }

    public synchronized void saveIncidents(Collection<RescueIncident> incidents) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(INCIDENT_HEADER);
        for (RescueIncident incident : incidents) {
            lines.add(formatIncident(incident));
        }
        writeLines(incidentFile, lines);
    }

    IncidentRecord parseIncident(String line, int lineNumber) throws InvalidCsvDataException {
        List<String> f = splitLine(line);
        if (f.size() != INCIDENT_COLUMNS) {
            throw new InvalidCsvDataException(error(incidentFile, lineNumber,
                    "expected " + INCIDENT_COLUMNS + " columns but found " + f.size()));
        }
        try {
            RescueIncident incident = new RescueIncident(
                    f.get(0).trim(),
                    Animal.fromType(f.get(1)),
                    AnimalCondition.valueOf(f.get(2).trim().toUpperCase()),
                    f.get(3).trim(),
                    Integer.parseInt(f.get(4).trim()),
                    Integer.parseInt(f.get(5).trim()),
                    parseYesNo(f.get(6)),
                    parseEnumList(Equipment.class, f.get(7)),
                    f.get(8).trim());
            IncidentStatus status = IncidentStatus.valueOf(f.get(11).trim().toUpperCase());
            String teamId = f.get(12).trim();
            LocalDateTime lastUpdate = LocalDateTime.parse(f.get(13).trim());
            return new IncidentRecord(incident, status, teamId.isEmpty() ? null : teamId, lastUpdate);
        } catch (InvalidAnimalTypeException | DateTimeParseException | IllegalArgumentException e) {
            throw new InvalidCsvDataException(error(incidentFile, lineNumber, e.getMessage()));
        }
    }

    private String formatIncident(RescueIncident incident) {
        return String.join(",",
                escape(incident.getIncidentId()),
                incident.getAnimal().getTypeName(),
                incident.getCondition().name(),
                escape(incident.getLocation()),
                String.valueOf(incident.getLocationRisk()),
                String.valueOf(incident.getNumberOfAnimals()),
                incident.isImmediateDanger() ? "Yes" : "No",
                joinEnums(incident.getSpecialRequirements()),
                escape(incident.getReporterContact()),
                String.valueOf(incident.getPriorityScore()),
                incident.getPriorityLevel() == null ? "" : incident.getPriorityLevel().name(),
                incident.getStatus().name(),
                incident.getAssignedTeam() == null ? "" : escape(incident.getAssignedTeam().getTeamId()),
                incident.getLastUpdate().withNano(0).toString());
    }

    // --------------------------------------------------------------- report

    public synchronized void saveReport(List<String> csvLines) throws IOException {
        writeLines(reportFile, csvLines);
    }

    public Path getReportFile() {
        return reportFile;
    }

    // -------------------------------------------------------------- helpers

    private List<String> readDataLines(Path file, String header) throws IOException {
        if (Files.notExists(file)) {
            createWithHeader(file, header);
            return new ArrayList<>();
        }
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line = reader.readLine(); // skip the header
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    lines.add(line);
                }
            }
        }
        return lines;
    }

    private void appendLine(Path file, String header, String line) throws IOException {
        if (Files.notExists(file)) {
            createWithHeader(file, header);
        }
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                StandardOpenOption.APPEND)) {
            writer.write(line);
            writer.newLine();
        }
    }

    private void writeLines(Path file, List<String> lines) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    private void createWithHeader(Path file, String header) throws IOException {
        writeLines(file, List.of(header));
    }

    /**
     * Skipped rows would be lost on the next save, so the original file is copied first.
     */
    private String backup(Path file) throws IOException {
        Path copy = file.resolveSibling(file.getFileName() + ".bak");
        Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
        return "Invalid rows were skipped. The original file was copied to " + copy.getFileName();
    }

    private String error(Path file, int lineNumber, String reason) {
        return "Invalid data in " + file.getFileName() + " line " + lineNumber + ": " + reason;
    }

    /**
     * Splits one CSV line into fields. A field wrapped in double quotes may contain commas,
     * and "" inside quotes means one double quote.
     */
    static List<String> splitLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    static String escape(String value) {
        if (value.contains(",") || value.contains("\"")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static List<String> splitList(String value) {
        List<String> items = new ArrayList<>();
        for (String part : value.split(";")) {
            if (!part.isBlank()) {
                items.add(part.trim());
            }
        }
        return items;
    }

    private static <E extends Enum<E>> List<E> parseEnumList(Class<E> type, String value) {
        List<E> items = new ArrayList<>();
        for (String part : splitList(value)) {
            items.add(Enum.valueOf(type, part.toUpperCase()));
        }
        return items;
    }

    private static String joinEnums(List<? extends Enum<?>> values) {
        List<String> names = new ArrayList<>();
        for (Enum<?> value : values) {
            names.add(value.name());
        }
        return String.join(";", names);
    }

    private static boolean parseYesNo(String value) {
        String v = value.trim().toUpperCase();
        if (v.equals("YES") || v.equals("TRUE")) {
            return true;
        }
        if (v.equals("NO") || v.equals("FALSE")) {
            return false;
        }
        throw new IllegalArgumentException("Immediate danger must be Yes or No, found: " + value);
    }
}
