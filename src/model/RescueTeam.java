package model;

import java.util.List;

public class RescueTeam {
    private final String teamId;
    private final List<String> teamMembers;
    private final List<AnimalCategory> animalCategories;
    private final List<Skill> rescueSkills;
    private final List<Equipment> equipment;
    private final int maxSimultaneousIncidents;
    private TeamStatus status;
    private int currentWorkload;


    public RescueTeam(String teamId,
                      List<String> teamMembers,
                      List<AnimalCategory> animalCategories,
                      List<Skill> rescueSkills,
                      List<Equipment> equipment,
                      int maxSimultaneousIncidents) {

        if (teamId == null || teamId.isBlank()) {
            throw new IllegalArgumentException("Team ID cannot be empty");
        }
        if (teamMembers == null || teamMembers.isEmpty()) {
            throw new IllegalArgumentException("Team must have at least one member");
        }
        if (animalCategories == null || animalCategories.isEmpty()) {
            throw new IllegalArgumentException("Team must handle at least one animal category");
        }
        if (rescueSkills == null || rescueSkills.isEmpty()) {
            throw new IllegalArgumentException("Team must have at least one rescue skill");
        }
        if (equipment == null) {
            throw new IllegalArgumentException("Equipment list cannot be null");
        }

        if (maxSimultaneousIncidents < 1) {
            throw new IllegalArgumentException("Max simultaneous incidents must be greater than 0");
        }

        this.teamId = teamId;
        this.teamMembers = List.copyOf(teamMembers);
        this.animalCategories = List.copyOf(animalCategories);
        this.rescueSkills = List.copyOf(rescueSkills);
        this.equipment = List.copyOf(equipment);
        this.maxSimultaneousIncidents = maxSimultaneousIncidents;
        this.status = TeamStatus.AVAILABLE;
        this.currentWorkload = 0;
    }

    public String getTeamId() {
        return teamId;
    }

    public List<String> getTeamMembers() {
        return teamMembers;
    }

    public List<AnimalCategory> getAnimalCategories() {
        return animalCategories;
    }

    public List<Skill> getRescueSkills() {
        return rescueSkills;
    }

    public List<Equipment> getEquipment() {
        return equipment;
    }

    public int getMaxSimultaneousIncidents() {
        return maxSimultaneousIncidents;
    }

    public TeamStatus getStatus() {
        return status;
    }

    public int getCurrentWorkload() {
        return currentWorkload;
    }

    public boolean canTakeIncident() {
        return status != TeamStatus.UNAVAILABLE && currentWorkload < maxSimultaneousIncidents;
    }

    public void assignIncident() {
        if (!canTakeIncident()) {
            throw new IllegalStateException("Team " + teamId + " cannot take another incident");
        }
        currentWorkload++;
        if (currentWorkload == maxSimultaneousIncidents) {
            status = TeamStatus.ASSIGNED;
        }
    }

    public void completeIncident() {
        if (currentWorkload == 0) {
            throw new IllegalStateException("Team " + teamId + " has no incidents to complete");
        }
        currentWorkload--;
        if (currentWorkload == 0 && status != TeamStatus.UNAVAILABLE) {
            status = TeamStatus.AVAILABLE;
        }
    }

    @Override
    public String toString() {
        return teamId + " | " + status + " | " + currentWorkload + "/" + maxSimultaneousIncidents;
    }
}
