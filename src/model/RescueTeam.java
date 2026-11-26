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

    /**
     * Takes the team off duty, so it cannot receive new incidents.
     */
    public void markUnavailable() {
        status = TeamStatus.UNAVAILABLE;
    }

    /**
     * Brings the team back on duty. It is Assigned if it is already at its maximum workload.
     */
    public void markAvailable() {
        status = currentWorkload >= maxSimultaneousIncidents ? TeamStatus.ASSIGNED : TeamStatus.AVAILABLE;
    }

    /**
     * Puts back a saved workload and status. Used when loading from the CSV file
     * and when a failed save has to be rolled back (UC04 line 8a).
     */
    public void restoreState(int savedWorkload, TeamStatus savedStatus) {
        if (savedStatus == null) {
            throw new IllegalArgumentException("Saved status cannot be null");
        }
        if (savedWorkload < 0 || savedWorkload > maxSimultaneousIncidents) {
            throw new IllegalArgumentException("Workload must be between 0 and " + maxSimultaneousIncidents);
        }
        this.currentWorkload = savedWorkload;
        this.status = savedStatus;
    }

    /**
     * Workload as a fraction of capacity, e.g. 1 of 4 = 0.25. Used to rank teams (UC03 line 6).
     */
    public double getWorkloadRatio() {
        return (double) currentWorkload / maxSimultaneousIncidents;
    }

    public int getRemainingCapacity() {
        return maxSimultaneousIncidents - currentWorkload;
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

    @Override
    public String toString() {
        return teamId + " | " + status + " | " + currentWorkload + "/" + maxSimultaneousIncidents;
    }
}
