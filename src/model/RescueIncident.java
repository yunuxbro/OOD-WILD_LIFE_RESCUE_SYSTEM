package model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class RescueIncident {
    private final String incidentId;
    private final Animal animal;
    private final AnimalCondition condition;
    private final String location;
    private final int locationRisk;
    private final int numberOfAnimals;
    private final boolean immediateDanger;
    private final List<Equipment> specialRequirements;
    private final String reporterContact;
    private int priorityScore;
    private PriorityLevel priorityLevel;
    private IncidentStatus status;
    private RescueTeam assignedTeam;
    private LocalDateTime lastUpdate;

    public RescueIncident(String incidentId,
                          Animal animal,
                          AnimalCondition condition,
                          String location,
                          int locationRisk,
                          int numberOfAnimals,
                          boolean immediateDanger,
                          List<Equipment> specialRequirements,
                          String reporterContact) {

        if (incidentId == null || incidentId.isBlank()) {
            throw new IllegalArgumentException("Incident ID cannot be empty");
        }
        if (animal == null) {
            throw new IllegalArgumentException("Animal cannot be null");
        }
        if (condition == null) {
            throw new IllegalArgumentException("Condition cannot be null");
        }
        if (location == null || location.isBlank()) {
            throw new IllegalArgumentException("Location cannot be empty");
        }
        if (locationRisk < 0 || locationRisk > 5) {
            throw new IllegalArgumentException("Location risk must be between 0 and 5");
        }
        if (numberOfAnimals < 1) {
            throw new IllegalArgumentException("Number of animals must be greater than 0");
        }
        if (specialRequirements == null) {
            throw new IllegalArgumentException("Special requirements list cannot be null");
        }
        if (reporterContact == null || reporterContact.isBlank()) {
            throw new IllegalArgumentException("Reporter contact cannot be empty");
        }

        this.incidentId = incidentId;
        this.animal = animal;
        this.condition = condition;
        this.location = location;
        this.locationRisk = locationRisk;
        this.numberOfAnimals = numberOfAnimals;
        this.immediateDanger = immediateDanger;
        this.specialRequirements = List.copyOf(specialRequirements);
        this.reporterContact = reporterContact;
        this.status = IncidentStatus.PENDING_ASSIGNMENT;
        this.lastUpdate = LocalDateTime.now();
    }

    /**
     * Moves the incident to the next stage. Only the order
     * Pending Assignment -> Assigned -> In Progress -> Completed is allowed (UC05 line 6a).
     */
    public void updateStatus(IncidentStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Status cannot be null");
        }
        boolean allowed = switch (status) {
            case PENDING_ASSIGNMENT -> newStatus == IncidentStatus.ASSIGNED;
            case ASSIGNED -> newStatus == IncidentStatus.IN_PROGRESS;
            case IN_PROGRESS -> newStatus == IncidentStatus.COMPLETED;
            case COMPLETED -> false;
        };
        if (!allowed) {
            throw new IllegalStateException("Cannot change from " + status + " to " + newStatus);
        }
        this.status = newStatus;
        this.lastUpdate = LocalDateTime.now();
    }

    public void assignPriority(int score, PriorityLevel level) {
        if (level == null) {
            throw new IllegalArgumentException("Priority level cannot be null");
        }
        if (score < 0 || score > 10) {
            throw new IllegalArgumentException("Score must be between 0 and 10");
        }
        this.priorityScore = score;
        this.priorityLevel = level;
        this.lastUpdate = LocalDateTime.now();
    }

    public void assignTeam(RescueTeam team) {
        if (team == null) {
            throw new IllegalArgumentException("Team cannot be null");
        }
        if (status != IncidentStatus.PENDING_ASSIGNMENT) {
            throw new IllegalStateException("Incident " + incidentId + " already has a team");
        }
        this.assignedTeam = team;
        updateStatus(IncidentStatus.ASSIGNED);
    }

    /**
     * Puts back a saved state. Used when loading from the CSV file and when a failed
     * save has to be rolled back (UC04 line 8a, UC05 line 8a).
     */
    public void restoreState(IncidentStatus savedStatus, RescueTeam savedTeam, LocalDateTime savedUpdate) {
        if (savedStatus == null || savedUpdate == null) {
            throw new IllegalArgumentException("Saved status and update time cannot be null");
        }
        if (savedStatus == IncidentStatus.PENDING_ASSIGNMENT && savedTeam != null) {
            throw new IllegalArgumentException("A pending incident cannot have a team");
        }
        if (savedStatus != IncidentStatus.PENDING_ASSIGNMENT && savedTeam == null) {
            throw new IllegalArgumentException("Incident with status " + savedStatus + " must have a team");
        }
        this.status = savedStatus;
        this.assignedTeam = savedTeam;
        this.lastUpdate = savedUpdate;
    }

    /**
     * Skills a team needs for this incident: the skills for the animal type,
     * plus first aid when the animal is injured.
     */
    public List<Skill> getRequiredSkills() {
        List<Skill> skills = new ArrayList<>(animal.getRequiredSkills());
        if (condition == AnimalCondition.INJURED && !skills.contains(Skill.ANIMAL_FIRST_AID)) {
            skills.add(Skill.ANIMAL_FIRST_AID);
        }
        return List.copyOf(skills);
    }

    /**
     * Active means a team is working on it (Assigned or In Progress).
     */
    public boolean isActive() {
        return status == IncidentStatus.ASSIGNED || status == IncidentStatus.IN_PROGRESS;
    }

    public String getIncidentId() {
        return incidentId;
    }

    public Animal getAnimal() {
        return animal;
    }

    public AnimalCondition getCondition() {
        return condition;
    }

    public String getLocation() {
        return location;
    }

    public int getLocationRisk() {
        return locationRisk;
    }

    public int getNumberOfAnimals() {
        return numberOfAnimals;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public List<Equipment> getSpecialRequirements() {
        return specialRequirements;
    }

    public String getReporterContact() {
        return reporterContact;
    }

    public int getPriorityScore() {
        return priorityScore;
    }

    public PriorityLevel getPriorityLevel() {
        return priorityLevel;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public RescueTeam getAssignedTeam() {
        return assignedTeam;
    }

    public LocalDateTime getLastUpdate() {
        return lastUpdate;
    }

    @Override
    public String toString() {
        return incidentId + " | " + animal.getTypeName() + " | " + condition + " | " + location + " | "
                + priorityLevel + " | " + status
                + " | " + (assignedTeam == null ? "None" : assignedTeam.getTeamId());
    }
}
