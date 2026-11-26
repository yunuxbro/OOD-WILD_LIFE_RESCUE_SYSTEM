package model;

import java.time.LocalDateTime;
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

        if(numberOfAnimals < 1){
            throw new IllegalArgumentException("Number of animals must be greater than 0");
        }
        if (location == null || location.isBlank()) {
            throw new IllegalArgumentException("Location must be shared");
        }
        if (incidentId == null || incidentId.isBlank()) {
            throw new IllegalArgumentException("Incident ID must be shared");
        }
        if (reporterContact == null || reporterContact.isBlank()) {
            throw new IllegalArgumentException("Reporter contact must be shared");
        }


        if (animal == null) {
            throw new IllegalArgumentException("Animal must be shared");
        }
        if (condition == null) {
            throw new IllegalArgumentException("Condition must be shared");
        }
        if (specialRequirements == null) {
            throw new IllegalArgumentException("Special requirements must be shared");
        }


        if (locationRisk < 0 || locationRisk > 5) {
            throw new IllegalArgumentException("Location risk must be between 0 and 5");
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

    public void updateStatus(IncidentStatus newStatus) {
        if(newStatus == null) {
            throw new IllegalArgumentException("Status must be shared");
        }
        boolean allowed = switch(status){
            case PENDING_ASSIGNMENT -> newStatus == IncidentStatus.ASSIGNED;
            case ASSIGNED -> newStatus == IncidentStatus.IN_PROGRESS;
            case IN_PROGRESS -> newStatus == IncidentStatus.COMPLETED;
            case COMPLETED -> false;


        };
        if(!allowed) {
            throw new IllegalStateException("Cannot change from " + status + " to " + newStatus);
        }
        this.status = newStatus;
        this.lastUpdate = LocalDateTime.now();
    }


    public void assignPriority(int score, PriorityLevel level) {
        if(level== null) {
            throw new IllegalArgumentException("Priority level must not be null");
        }
        if(score < 0 || score > 10) {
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
        return incidentId + " | " + animal.getClass().getSimpleName() + " | " + condition + " | " + location + " | " + priorityLevel + " | " + status
                + " | " + (assignedTeam == null ? "None" : assignedTeam.getTeamId());




    }
}
