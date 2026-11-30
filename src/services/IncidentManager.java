package services;

import exception.DuplicateIncidentException;
import exception.DuplicateTeamException;
import exception.InvalidAnimalTypeException;
import exception.TeamAssignmentException;
import model.Animal;
import model.IncidentRequest;
import model.IncidentStatus;
import model.RescueIncident;
import model.RescueTeam;
import model.TeamStatus;
import util.FileManager;
import util.IncidentRecord;
import util.TeamRecord;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Keeps all incidents and teams in memory and carries out the use cases
 * (report, register, find, assign, update). Every change is saved to the CSV files,
 * and rolled back in memory if the save fails.
 */
public class IncidentManager {

    private static final String ID_PREFIX = "INC-";
    private static final int THREAD_COUNT = 4;

    private final Map<String, RescueIncident> incidents = new ConcurrentHashMap<>();
    private final Map<String, RescueTeam> teams = new ConcurrentHashMap<>();
    private final AtomicInteger lastIncidentNumber = new AtomicInteger(0);

    private final FileManager fileManager;
    private final PriorityCalculator priorityCalculator;
    private final TeamMatcher teamMatcher;

    public IncidentManager(FileManager fileManager, PriorityCalculator priorityCalculator, TeamMatcher teamMatcher) {
        if (fileManager == null || priorityCalculator == null || teamMatcher == null) {
            throw new IllegalArgumentException("Manager dependencies cannot be null");
        }
        this.fileManager = fileManager;
        this.priorityCalculator = priorityCalculator;
        this.teamMatcher = teamMatcher;
    }

    // ---------------------------------------------------------------- loading

    /**
     * Loads teams and incidents from the CSV files. Bad rows are skipped and returned as warnings.
     * Priorities are recalculated concurrently, and team workloads are rebuilt from the active incidents.
     */
    public synchronized List<String> loadData() throws IOException {
        List<String> warnings = new ArrayList<>();
        incidents.clear();
        teams.clear();

        List<TeamRecord> teamRecords = fileManager.loadTeams(warnings);
        for (TeamRecord record : teamRecords) {
            String id = record.team().getTeamId();
            if (teams.putIfAbsent(key(id), record.team()) != null) {
                warnings.add("Duplicate team ID " + id + " in teams.csv - row skipped");
            }
        }

        List<IncidentRecord> incidentRecords = fileManager.loadIncidents(warnings);
        List<IncidentRecord> accepted = new ArrayList<>();
        for (IncidentRecord record : incidentRecords) {
            try {
                addLoadedIncident(record.incident());
                accepted.add(record);
            } catch (DuplicateIncidentException e) {
                warnings.add(e.getMessage() + " - row skipped");
            }
        }

        List<RescueIncident> loaded = new ArrayList<>();
        for (IncidentRecord record : accepted) {
            loaded.add(record.incident());
        }
        priorityCalculator.assessAllConcurrently(loaded);

        for (IncidentRecord record : accepted) {
            restoreIncident(record, warnings);
        }
        rebuildTeamWorkloads(teamRecords, warnings);
        return warnings;
    }

    private void addLoadedIncident(RescueIncident incident) throws DuplicateIncidentException {
        String id = incident.getIncidentId();
        if (incidents.putIfAbsent(key(id), incident) != null) {
            throw new DuplicateIncidentException("Duplicate incident ID " + id);
        }
        lastIncidentNumber.accumulateAndGet(numberOf(id), Math::max);
    }

    private void restoreIncident(IncidentRecord record, List<String> warnings) {
        RescueIncident incident = record.incident();
        RescueTeam team = null;
        if (record.assignedTeamId() != null) {
            team = teams.get(key(record.assignedTeamId()));
            if (team == null) {
                warnings.add("Incident " + incident.getIncidentId() + " refers to unknown team "
                        + record.assignedTeamId() + " - kept as Pending Assignment");
                incident.restoreState(IncidentStatus.PENDING_ASSIGNMENT, null, record.savedUpdate());
                return;
            }
        }
        try {
            incident.restoreState(record.savedStatus(), team, record.savedUpdate());
        } catch (IllegalArgumentException e) {
            warnings.add("Incident " + incident.getIncidentId() + ": " + e.getMessage()
                    + " - kept as Pending Assignment");
            incident.restoreState(IncidentStatus.PENDING_ASSIGNMENT, null, record.savedUpdate());
        }
    }

    private void rebuildTeamWorkloads(List<TeamRecord> teamRecords, List<String> warnings) {
        Map<String, Integer> activeCount = new HashMap<>();
        for (RescueIncident incident : incidents.values()) {
            if (incident.isActive()) {
                activeCount.merge(incident.getAssignedTeam().getTeamId(), 1, Integer::sum);
            }
        }
        for (TeamRecord record : teamRecords) {
            RescueTeam team = record.team();
            if (teams.get(key(team.getTeamId())) != team) {
                continue; // duplicate row that was skipped
            }
            int workload = activeCount.getOrDefault(team.getTeamId(), 0);
            if (workload > team.getMaxSimultaneousIncidents()) {
                warnings.add("Team " + team.getTeamId() + " has " + workload
                        + " active incidents, more than its maximum of " + team.getMaxSimultaneousIncidents());
                workload = team.getMaxSimultaneousIncidents();
            }
            TeamStatus status;
            if (record.savedStatus() == TeamStatus.UNAVAILABLE) {
                status = TeamStatus.UNAVAILABLE;
            } else if (workload == 0) {
                status = TeamStatus.AVAILABLE;
            } else if (workload == team.getMaxSimultaneousIncidents()) {
                status = TeamStatus.ASSIGNED;
            } else {
                status = record.savedStatus();
            }
            team.restoreState(workload, status);
        }
    }

    // ------------------------------------------------------------- UC01 report

    /**
     * Report Incident (UC01): validates the details, gives a unique ID, calculates the priority,
     * stores the incident as Pending Assignment and appends it to the CSV file.
     */
    public RescueIncident reportIncident(IncidentRequest request)
            throws InvalidAnimalTypeException, DuplicateIncidentException, IOException {
        if (request == null) {
            throw new IllegalArgumentException("Incident details cannot be null");
        }
        Animal animal = Animal.fromType(request.animalType());
        String id = generateIncidentId();
        RescueIncident incident = new RescueIncident(id, animal, request.condition(), request.location(),
                request.locationRisk(), request.numberOfAnimals(), request.immediateDanger(),
                request.specialRequirements(), request.reporterContact());
        priorityCalculator.assessIncident(incident);
        saveNewIncident(incident);
        return incident;
    }

    private synchronized void saveNewIncident(RescueIncident incident) throws DuplicateIncidentException, IOException {
        String id = incident.getIncidentId();
        if (incidents.putIfAbsent(key(id), incident) != null) {
            throw new DuplicateIncidentException("Incident ID " + id + " already exists");
        }
        try {
            fileManager.appendIncident(incident);
        } catch (IOException e) {
            incidents.remove(key(id)); // UC01 line 6a
            throw e;
        }
    }

    /**
     * Gives the next free ID such as INC-004. The counter is atomic, so two threads
     * never get the same number (UC01 line 2a). Taken IDs are skipped (UC01 line 4a).
     */
    String generateIncidentId() {
        String id;
        do {
            id = String.format(ID_PREFIX + "%03d", lastIncidentNumber.incrementAndGet());
        } while (incidents.containsKey(key(id)));
        return id;
    }

    /**
     * Processes several incoming reports at the same time, each in its own thread (UC01 line 2a).
     * Returns one result line per report.
     */
    public List<String> reportIncidentsConcurrently(List<IncidentRequest> requests) {
        List<String> results = new ArrayList<>();
        if (requests == null || requests.isEmpty()) {
            return results;
        }
        ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (IncidentRequest request : requests) {
                futures.add(executor.submit(() -> {
                    String thread = Thread.currentThread().getName();
                    try {
                        RescueIncident incident = reportIncident(request);
                        return "[" + thread + "] Created " + incident.getIncidentId() + " ("
                                + incident.getPriorityLevel() + ")";
                    } catch (InvalidAnimalTypeException | DuplicateIncidentException | IOException
                             | IllegalArgumentException e) {
                        return "[" + thread + "] Rejected: " + e.getMessage();
                    }
                }));
            }
            for (Future<String> future : futures) {
                results.add(future.get());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            results.add("Processing was interrupted");
        } catch (ExecutionException e) {
            results.add("Processing failed: " + e.getCause().getMessage());
        } finally {
            executor.shutdown();
        }
        return results;
    }

    // ------------------------------------------------------------ UC02 register

    /**
     * Register Rescue Team (UC02). The team object has already checked its own details.
     */
    public synchronized void registerTeam(RescueTeam team) throws DuplicateTeamException, IOException {
        if (team == null) {
            throw new IllegalArgumentException("Team cannot be null");
        }
        String id = team.getTeamId();
        if (teams.putIfAbsent(key(id), team) != null) {
            throw new DuplicateTeamException("Team ID " + id + " already exists"); // UC02 line 5a
        }
        try {
            fileManager.appendTeam(team);
        } catch (IOException e) {
            teams.remove(key(id)); // UC02 line 7a
            throw e;
        }
    }

    public synchronized void setTeamAvailability(String teamId, boolean available) throws IOException {
        RescueTeam team = requireTeam(teamId);
        int previousWorkload = team.getCurrentWorkload();
        TeamStatus previousStatus = team.getStatus();
        if (available) {
            team.markAvailable();
        } else {
            team.markUnavailable();
        }
        try {
            fileManager.saveTeams(getTeams());
        } catch (IOException e) {
            team.restoreState(previousWorkload, previousStatus);
            throw e;
        }
    }

    // ---------------------------------------------------------------- UC03 find

    /**
     * Find Suitable Teams (UC03). Returns an empty list when no team is eligible,
     * and the incident stays Pending Assignment (line 6a).
     */
    public List<RescueTeam> findSuitableTeams(String incidentId) {
        RescueIncident incident = requireIncident(incidentId);
        if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
            throw new IllegalStateException("Incident " + incidentId + " is already " + incident.getStatus());
        }
        return teamMatcher.findSuitableTeams(incident, getTeams());
    }

    /**
     * Match Incidents in Parallel (UC03 line 3a) for every pending incident.
     */
    public Map<RescueIncident, List<RescueTeam>> matchAllPendingInParallel() {
        return teamMatcher.findSuitableTeamsInParallel(getPendingQueue(), getTeams());
    }

    // -------------------------------------------------------------- UC04 assign

    /**
     * Assign Rescue Team (UC04). The method is synchronized, which acts as the lock on the
     * incident and team records, so the same team cannot be double booked.
     */
    public synchronized void assignTeam(String incidentId, String teamId) throws TeamAssignmentException, IOException {
        RescueIncident incident = requireIncident(incidentId);
        RescueTeam team = requireTeam(teamId);
        if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
            throw new TeamAssignmentException("Incident " + incidentId + " is already " + incident.getStatus());
        }
        teamMatcher.checkEligibility(team, incident); // UC04 lines 3a and 3b

        IncidentStatus previousStatus = incident.getStatus();
        LocalDateTime previousUpdate = incident.getLastUpdate();
        int previousWorkload = team.getCurrentWorkload();
        TeamStatus previousTeamStatus = team.getStatus();

        team.assignIncident();
        incident.assignTeam(team);
        try {
            saveAll();
        } catch (IOException e) {
            incident.restoreState(previousStatus, null, previousUpdate); // UC04 line 8a
            team.restoreState(previousWorkload, previousTeamStatus);
            throw e;
        }
    }

    // -------------------------------------------------------------- UC05 update

    /**
     * Update Incident Status (UC05). When actingTeamId is given, only that team's incidents
     * can be updated (line 1a). Completing an incident releases the team workload (line 6).
     */
    public synchronized void updateIncidentStatus(String incidentId, IncidentStatus newStatus, String actingTeamId)
            throws IOException {
        RescueIncident incident = requireIncident(incidentId);
        RescueTeam team = incident.getAssignedTeam();
        if (actingTeamId != null && (team == null || !team.getTeamId().equalsIgnoreCase(actingTeamId))) {
            throw new IllegalStateException("Access denied: incident " + incidentId
                    + " is not assigned to team " + actingTeamId);
        }

        IncidentStatus previousStatus = incident.getStatus();
        LocalDateTime previousUpdate = incident.getLastUpdate();
        int previousWorkload = team == null ? 0 : team.getCurrentWorkload();
        TeamStatus previousTeamStatus = team == null ? null : team.getStatus();

        incident.updateStatus(newStatus); // throws if the change is not allowed (line 4a)
        if (newStatus == IncidentStatus.COMPLETED) {
            team.completeIncident(); // Release Team Workload
        }
        try {
            saveAll();
        } catch (IOException e) {
            incident.restoreState(previousStatus, team, previousUpdate); // UC05 line 7a
            if (team != null) {
                team.restoreState(previousWorkload, previousTeamStatus);
            }
            throw e;
        }
    }

    // -------------------------------------------------------------- UC06 report

    public void saveReport(List<String> csvLines) throws IOException {
        fileManager.saveReport(csvLines);
    }

    public String getReportFileName() {
        return fileManager.getReportFile().toString();
    }

    // ------------------------------------------------------------------ queries

    public Optional<RescueIncident> findIncident(String incidentId) {
        return incidentId == null ? Optional.empty() : Optional.ofNullable(incidents.get(key(incidentId)));
    }

    public Optional<RescueTeam> findTeam(String teamId) {
        return teamId == null ? Optional.empty() : Optional.ofNullable(teams.get(key(teamId)));
    }

    /**
     * All incidents in ID order. Returns a copy, so callers cannot change the stored map.
     */
    public List<RescueIncident> getAllIncidents() {
        List<RescueIncident> list = new ArrayList<>(incidents.values());
        list.sort(Comparator.comparing(RescueIncident::getIncidentId));
        return list;
    }

    /**
     * Pending incidents in the order they should be handled: immediate danger first (UC01 line 5a),
     * then highest priority score, then oldest ID.
     */
    public List<RescueIncident> getPendingQueue() {
        List<RescueIncident> pending = new ArrayList<>();
        for (RescueIncident incident : incidents.values()) {
            if (incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT) {
                pending.add(incident);
            }
        }
        pending.sort(Comparator.comparing(RescueIncident::isImmediateDanger, Comparator.reverseOrder())
                .thenComparing(RescueIncident::getPriorityScore, Comparator.reverseOrder())
                .thenComparing(RescueIncident::getIncidentId));
        return pending;
    }

    public List<RescueTeam> getTeams() {
        List<RescueTeam> list = new ArrayList<>(teams.values());
        list.sort(Comparator.comparing(RescueTeam::getTeamId));
        return list;
    }

    // ------------------------------------------------------------------ helpers

    private void saveAll() throws IOException {
        fileManager.saveIncidents(getAllIncidents());
        fileManager.saveTeams(getTeams());
    }

    private RescueIncident requireIncident(String incidentId) {
        return findIncident(incidentId)
                .orElseThrow(() -> new IllegalArgumentException("No incident found with ID " + incidentId));
    }

    private RescueTeam requireTeam(String teamId) {
        return findTeam(teamId)
                .orElseThrow(() -> new IllegalArgumentException("No team found with ID " + teamId));
    }

    /**
     * IDs are matched without caring about case or spaces, so "t01 " finds team T01.
     */
    private static String key(String id) {
        return id.trim().toUpperCase();
    }

    private int numberOf(String incidentId) {
        if (incidentId.startsWith(ID_PREFIX)) {
            try {
                return Integer.parseInt(incidentId.substring(ID_PREFIX.length()));
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return 0;
    }
}
