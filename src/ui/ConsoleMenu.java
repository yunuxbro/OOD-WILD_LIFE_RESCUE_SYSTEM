package ui;

import exception.DuplicateIncidentException;
import exception.DuplicateTeamException;
import exception.InvalidAnimalTypeException;
import exception.TeamAssignmentException;
import model.AnimalCategory;
import model.AnimalCondition;
import model.Equipment;
import model.IncidentRequest;
import model.IncidentStatus;
import model.PriorityLevel;
import model.RescueIncident;
import model.RescueTeam;
import model.Skill;
import services.IncidentManager;
import services.ReportGenerator;
import util.InputHelper;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Console menu with a role selection: reporter, rescue coordinator or rescue team.
 * It only reads input and prints results; the rules live in IncidentManager and the model classes.
 */
public class ConsoleMenu {

    private static final String LINE = "=".repeat(90);

    private final IncidentManager manager;
    private final InputHelper input;

    public ConsoleMenu(IncidentManager manager, InputHelper input) {
        this.manager = manager;
        this.input = input;
    }

    /**
     * Start screen: the user first says who they are, then only sees the options for that role.
     * The roles and their options are the actors and use cases of the use case diagram.
     */
    public void run() {
        while (true) {
            printTitle("URBAN WILDLIFE RESCUE COORDINATION SYSTEM");
            System.out.println("  Who are you?");
            System.out.println("  1) Reporter             I want to report an animal that needs help");
            System.out.println("  2) Rescue Coordinator   I manage incidents, teams and reports");
            System.out.println("  3) Rescue Team          I want to update the progress of my rescues");
            System.out.println("  0) Exit");
            System.out.println(LINE);
            int role = input.readInt("Choose your role: ", 0, 3);
            System.out.println();
            switch (role) {
                case 1 -> reporterMenu();
                case 2 -> coordinatorMenu();
                case 3 -> teamMenu();
                default -> {
                    System.out.println("Goodbye.");
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------ role menus

    private void reporterMenu() {
        while (true) {
            printTitle("REPORTER MENU");
            System.out.println("  1) Report incident");
            System.out.println("  0) Change role");
            System.out.println(LINE);
            if (input.readInt("Choose an option: ", 0, 1) == 0) {
                System.out.println();
                return;
            }
            runOption(this::reportIncident);
        }
    }

    private void teamMenu() {
        String teamId = input.readText("Your team ID: ").toUpperCase();
        if (manager.findTeam(teamId).isEmpty()) {
            System.out.println("ERROR: No team found with ID " + teamId);
            System.out.println();
            return;
        }
        while (true) {
            printTitle("RESCUE TEAM MENU - " + teamId);
            System.out.println("  1) Update incident status");
            System.out.println("  0) Change role");
            System.out.println(LINE);
            if (input.readInt("Choose an option: ", 0, 1) == 0) {
                System.out.println();
                return;
            }
            runOption(() -> updateStatus(teamId));
        }
    }

    private void coordinatorMenu() {
        while (true) {
            printTitle("RESCUE COORDINATOR MENU");
            System.out.println("  INCIDENTS                          TEAMS");
            System.out.println("  1) Report incident                 7) Register rescue team");
            System.out.println("  2) View pending incident queue     8) View rescue teams");
            System.out.println("  3) View all incidents              9) Change team availability");
            System.out.println("  4) Find suitable teams");
            System.out.println("  5) Assign rescue team              REPORTS AND PARALLEL PROCESSING");
            System.out.println("  6) Update incident status         10) Generate rescue report");
            System.out.println("                                    11) Match all pending incidents");
            System.out.println("  0) Change role                    12) Process several reports at once");
            System.out.println(LINE);
            int choice = input.readInt("Choose an option: ", 0, 12);
            if (choice == 0) {
                System.out.println();
                return;
            }
            runOption(() -> handleCoordinator(choice));
        }
    }

    private void handleCoordinator(int choice) {
        switch (choice) {
            case 1 -> reportIncident();
            case 2 -> printIncidents("PENDING INCIDENT QUEUE (most urgent first)", manager.getPendingQueue());
            case 3 -> printIncidents("ALL INCIDENTS", manager.getAllIncidents());
            case 4 -> findSuitableTeams();
            case 5 -> assignTeam();
            case 6 -> updateStatus(null);
            case 7 -> registerTeam();
            case 8 -> printTeams(manager.getTeams());
            case 9 -> changeAvailability();
            case 10 -> generateReport();
            case 11 -> matchAllInParallel();
            case 12 -> processConcurrentReports();
            default -> System.out.println("Unknown option.");
        }
    }

    /**
     * Runs one menu option. If a rule is broken (e.g. an invalid status change),
     * the message is shown and the user goes back to the menu.
     */
    private void runOption(Runnable option) {
        System.out.println();
        try {
            option.run();
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
        System.out.println();
    }

    private void printTitle(String title) {
        System.out.println(LINE);
        System.out.println("  " + title);
        System.out.println(LINE);
    }

    // ------------------------------------------------------------------ UC01

    private void reportIncident() {
        System.out.println("--- REPORT INCIDENT ---");
        String animalType = input.readText("Animal type (Bird, Mammal or Reptile): ");
        System.out.println("Condition:");
        AnimalCondition condition = input.readEnum("Choose condition: ", AnimalCondition.class);
        String location = input.readText("Approximate location: ");
        int locationRisk = input.readInt("Location risk (0 = safe ... 5 = very dangerous, e.g. main road): ", 0, 5);
        int count = input.readInt("Number of animals: ", 1, 1000);
        boolean danger = input.readYesNo("Is the animal in immediate danger?");
        System.out.println("Special requirements (comma separated numbers, empty for none):");
        List<Equipment> requirements = input.readEnumList("Equipment needed: ", Equipment.class, true);
        String contact = input.readText("Reporter contact (phone or email): ");

        if (!input.readYesNo("Submit this report?")) {
            System.out.println("Report cancelled.");
            return;
        }
        IncidentRequest request = new IncidentRequest(animalType, condition, location, locationRisk, count,
                danger, requirements, contact);
        try {
            RescueIncident incident = manager.reportIncident(request);
            System.out.println("Incident saved.");
            System.out.println("  Incident ID : " + incident.getIncidentId());
            System.out.println("  Priority    : " + incident.getPriorityLevel()
                    + " (score " + incident.getPriorityScore() + "/10)");
            System.out.println("  Status      : " + incident.getStatus());
            if (incident.isImmediateDanger()) {
                System.out.println("  !!! IMMEDIATE DANGER ALERT: " + incident.getIncidentId()
                        + " is at the top of the pending queue !!!");
            }
        } catch (InvalidAnimalTypeException e) {
            System.out.println("ERROR: " + e.getMessage() + ". Report not saved, please try again.");
        } catch (DuplicateIncidentException e) {
            System.out.println("ERROR: " + e.getMessage());
        } catch (IOException e) {
            System.out.println("SAVE ERROR: could not write the incidents file (" + e.getMessage()
                    + "). The incident was not stored.");
        }
    }

    private void processConcurrentReports() {
        System.out.println("--- PROCESS SEVERAL REPORTS AT ONCE ---");
        System.out.println("Sending 5 sample reports at the same time (one is invalid on purpose)...");
        List<IncidentRequest> samples = List.of(
                new IncidentRequest("Reptile", AnimalCondition.TRAPPED, "Borella junction drain", 4, 1, true,
                        List.of(Equipment.SNAKE_HOOK, Equipment.REPTILE_BOX), "0771234567"),
                new IncidentRequest("Bird", AnimalCondition.INJURED, "Viharamahadevi Park", 1, 2, false,
                        List.of(Equipment.ANIMAL_CARRIER), "0719876543"),
                new IncidentRequest("Mammal", AnimalCondition.ABANDONED, "Wellawatte, Galle Road", 3, 4, false,
                        List.of(Equipment.ANIMAL_CARRIER), "0754567890"),
                new IncidentRequest("Fish", AnimalCondition.DISPLACED, "Beira Lake", 2, 1, false,
                        List.of(), "0761112223"),
                new IncidentRequest("Mammal", AnimalCondition.INJURED, "Nugegoda flyover", 5, 1, true,
                        List.of(Equipment.CATCH_POLE), "0703334445"));
        for (String line : manager.reportIncidentsConcurrently(samples)) {
            System.out.println("  " + line);
        }
    }

    // ------------------------------------------------------------------ UC02

    private void registerTeam() {
        System.out.println("--- REGISTER RESCUE TEAM ---");
        String teamId = input.readText("Team ID (e.g. T06): ").toUpperCase();
        if (manager.findTeam(teamId).isPresent()) {
            System.out.println("ERROR: Team ID " + teamId + " already exists. Please use a unique ID.");
            return;
        }
        List<String> members = input.readTextList("Team members (comma separated names): ");
        System.out.println("Animal categories the team can handle:");
        List<AnimalCategory> categories = input.readEnumList("Categories: ", AnimalCategory.class, false);
        System.out.println("Rescue skills:");
        List<Skill> skills = input.readEnumList("Skills: ", Skill.class, false);
        System.out.println("Available equipment:");
        List<Equipment> equipment = input.readEnumList("Equipment: ", Equipment.class, false);
        int max = input.readInt("Maximum simultaneous incidents: ", 1, 20);

        if (!input.readYesNo("Register this team?")) {
            System.out.println("Registration cancelled.");
            return;
        }
        try {
            RescueTeam team = new RescueTeam(teamId, members, categories, skills, equipment, max);
            manager.registerTeam(team);
            System.out.println("Team registered: " + team);
        } catch (DuplicateTeamException e) {
            System.out.println("ERROR: " + e.getMessage());
        } catch (IOException e) {
            System.out.println("SAVE ERROR: could not write the teams file (" + e.getMessage()
                    + "). The team was not stored.");
        }
    }

    private void changeAvailability() {
        System.out.println("--- CHANGE TEAM AVAILABILITY ---");
        printTeams(manager.getTeams());
        String teamId = input.readText("Team ID: ");
        boolean available = input.readYesNo("Is the team on duty (available for new incidents)?");
        try {
            manager.setTeamAvailability(teamId, available);
            System.out.println("Updated: " + manager.findTeam(teamId).orElseThrow());
        } catch (IOException e) {
            System.out.println("SAVE ERROR: " + e.getMessage() + ". No change was made.");
        }
    }

    // ------------------------------------------------------------------ UC03

    private void findSuitableTeams() {
        System.out.println("--- FIND SUITABLE TEAMS ---");
        Optional<RescueIncident> incident = choosePendingIncident();
        if (incident.isEmpty()) {
            return;
        }
        showCandidates(incident.get(), manager.findSuitableTeams(incident.get().getIncidentId()));
    }

    private void matchAllInParallel() {
        System.out.println("--- MATCH ALL PENDING INCIDENTS (PARALLEL) ---");
        Map<RescueIncident, List<RescueTeam>> results = manager.matchAllPendingInParallel();
        if (results.isEmpty()) {
            System.out.println("There are no pending incidents.");
            return;
        }
        for (Map.Entry<RescueIncident, List<RescueTeam>> entry : results.entrySet()) {
            RescueIncident incident = entry.getKey();
            List<RescueTeam> teams = entry.getValue();
            System.out.printf("  %-8s %-8s %-9s -> %s%n", incident.getIncidentId(),
                    incident.getAnimal().getTypeName(), incident.getPriorityLevel(),
                    teams.isEmpty() ? "No suitable team available (stays pending)"
                            : String.join(", ", teams.stream().map(RescueTeam::getTeamId).toList()));
        }
    }

    // ------------------------------------------------------------------ UC04

    private void assignTeam() {
        System.out.println("--- ASSIGN RESCUE TEAM ---");
        Optional<RescueIncident> chosen = choosePendingIncident();
        if (chosen.isEmpty()) {
            return;
        }
        RescueIncident incident = chosen.get();
        List<RescueTeam> candidates = manager.findSuitableTeams(incident.getIncidentId());
        showCandidates(incident, candidates);
        if (candidates.isEmpty()) {
            return;
        }
        String teamId = input.readText("Team ID to assign: ");
        System.out.println("Assign " + teamId.toUpperCase() + " to " + incident.getIncidentId()
                + " (" + incident.getAnimal().getTypeName() + ", " + incident.getLocation() + ")?");
        if (!input.readYesNo("Confirm assignment")) {
            System.out.println("Assignment cancelled. No data was changed."); // UC04 line 3a
            return;
        }
        try {
            manager.assignTeam(incident.getIncidentId(), teamId);
            System.out.println("Assigned. " + incident);
            System.out.println("Team now: " + manager.findTeam(teamId).orElseThrow());
        } catch (TeamAssignmentException e) {
            System.out.println("ASSIGNMENT REJECTED: " + e.getMessage());
        } catch (IOException e) {
            System.out.println("SAVE ERROR: " + e.getMessage() + ". The assignment was rolled back.");
        }
    }

    // ------------------------------------------------------------------ UC05

    /**
     * @param actingTeamId the team doing the update, or null when the coordinator does it
     */
    private void updateStatus(String actingTeamId) {
        System.out.println("--- UPDATE INCIDENT STATUS ---");
        List<RescueIncident> open = manager.getAllIncidents().stream()
                .filter(RescueIncident::isActive)
                .filter(i -> actingTeamId == null
                        || i.getAssignedTeam().getTeamId().equalsIgnoreCase(actingTeamId))
                .toList();
        printIncidents("INCIDENTS THAT CAN BE UPDATED", open);
        if (open.isEmpty()) {
            return;
        }
        String incidentId = input.readText("Incident ID: ");
        RescueIncident incident = manager.findIncident(incidentId).orElse(null);
        if (incident == null) {
            System.out.println("ERROR: No incident found with ID " + incidentId);
            return;
        }
        if (!open.contains(incident)) {
            // UC05 line 4a: another team's incident, or one that is pending or completed
            System.out.println("ACCESS DENIED: only the incidents in the list above can be updated.");
            return;
        }
        IncidentStatus next = incident.getStatus() == IncidentStatus.ASSIGNED
                ? IncidentStatus.IN_PROGRESS : IncidentStatus.COMPLETED;
        System.out.println("Current status: " + incident.getStatus() + "   Allowed next status: " + next);
        IncidentStatus newStatus = input.readEnum("New status: ", IncidentStatus.class);
        try {
            manager.updateIncidentStatus(incidentId, newStatus, actingTeamId);
            System.out.println("Updated. " + incident);
            RescueTeam team = incident.getAssignedTeam();
            System.out.println("Team " + team.getTeamId() + " is now " + team.getStatus()
                    + " (workload " + team.getCurrentWorkload() + "/" + team.getMaxSimultaneousIncidents() + ")");
        } catch (IOException e) {
            System.out.println("SAVE ERROR: " + e.getMessage() + ". The previous status was restored.");
        }
    }

    // ------------------------------------------------------------------ UC06

    private void generateReport() {
        System.out.println("--- GENERATE RESCUE REPORT ---");
        IncidentStatus statusFilter = null;
        PriorityLevel priorityFilter = null;
        if (input.readYesNo("Filter the report?")) {
            System.out.println("Status filter (empty for all):");
            statusFilter = input.readOptionalEnum("Status: ", IncidentStatus.class);
            System.out.println("Priority filter (empty for all):");
            priorityFilter = input.readOptionalEnum("Priority: ", PriorityLevel.class);
        }
        ReportGenerator report = new ReportGenerator(manager.getAllIncidents(), manager.getTeams(),
                statusFilter, priorityFilter);
        System.out.println(report.toText());
        try {
            manager.saveReport(report.toCsvLines());
            System.out.println("Report saved to " + manager.getReportFileName());
        } catch (IOException e) {
            System.out.println("FILE WRITE ERROR: " + e.getMessage() + ". The report is shown above only.");
        }
    }

    // --------------------------------------------------------------- helpers

    private Optional<RescueIncident> choosePendingIncident() {
        List<RescueIncident> pending = manager.getPendingQueue();
        printIncidents("PENDING INCIDENTS", pending);
        if (pending.isEmpty()) {
            return Optional.empty();
        }
        String id = input.readText("Incident ID: ");
        Optional<RescueIncident> incident = manager.findIncident(id);
        if (incident.isEmpty()) {
            System.out.println("ERROR: No incident found with ID " + id);
        } else if (incident.get().getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
            System.out.println("Incident " + incident.get().getIncidentId() + " is already "
                    + incident.get().getStatus() + ". Please choose from the refreshed list.");
            return Optional.empty();
        }
        return incident;
    }

    private void showCandidates(RescueIncident incident, List<RescueTeam> teams) {
        System.out.println("Incident " + incident.getIncidentId() + " needs: category "
                + incident.getAnimal().getCategory() + ", skills " + incident.getRequiredSkills()
                + ", equipment " + incident.getSpecialRequirements());
        if (manager.getTeams().isEmpty()) {
            System.out.println("No teams are registered. The incident remains Pending Assignment.");
            return;
        }
        if (teams.isEmpty()) {
            System.out.println("No suitable team available. The incident remains Pending Assignment.");
            return;
        }
        System.out.println("Suitable teams (best first):");
        System.out.printf("  %-4s %-8s %-10s %-9s %-30s %s%n", "#", "Team", "Status", "Capacity", "Members",
                "Equipment");
        int rank = 1;
        for (RescueTeam team : teams) {
            System.out.printf("  %-4d %-8s %-10s %-9s %-30s %s%n", rank++, team.getTeamId(), team.getStatus(),
                    team.getRemainingCapacity() + " left", String.join(", ", team.getTeamMembers()),
                    team.getEquipment());
        }
    }

    private void printIncidents(String title, List<RescueIncident> incidents) {
        System.out.println(title);
        if (incidents.isEmpty()) {
            System.out.println("  No incidents.");
            return;
        }
        System.out.printf("  %-8s %-8s %-10s %-24s %-6s %-12s %-19s %s%n", "ID", "Animal", "Condition",
                "Location", "Danger", "Priority", "Status", "Team");
        for (RescueIncident i : incidents) {
            String location = i.getLocation().length() > 24 ? i.getLocation().substring(0, 21) + "..."
                    : i.getLocation();
            System.out.printf("  %-8s %-8s %-10s %-24s %-6s %-12s %-19s %s%n", i.getIncidentId(),
                    i.getAnimal().getTypeName(), i.getCondition(), location, i.isImmediateDanger() ? "YES" : "no",
                    i.getPriorityLevel() + "(" + i.getPriorityScore() + ")", i.getStatus(),
                    i.getAssignedTeam() == null ? "-" : i.getAssignedTeam().getTeamId());
        }
    }

    private void printTeams(List<RescueTeam> teams) {
        System.out.println("RESCUE TEAMS");
        if (teams.isEmpty()) {
            System.out.println("  No teams registered.");
            return;
        }
        for (RescueTeam t : teams) {
            System.out.printf("  %-6s %-12s workload %d/%d%n", t.getTeamId(), t.getStatus(),
                    t.getCurrentWorkload(), t.getMaxSimultaneousIncidents());
            System.out.println("         Members   : " + String.join(", ", t.getTeamMembers()));
            System.out.println("         Handles   : " + t.getAnimalCategories());
            System.out.println("         Skills    : " + t.getRescueSkills());
            System.out.println("         Equipment : " + t.getEquipment());
        }
    }
}
