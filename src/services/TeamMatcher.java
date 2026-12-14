package services;

import exception.TeamAssignmentException;
import model.Equipment;
import model.RescueIncident;
import model.RescueTeam;
import model.Skill;
import model.TeamStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Finds and ranks the teams that can respond to an incident (UC03).
 */
public class TeamMatcher {

    private static final int THREAD_COUNT = 4;

    /**
     * Check Team Eligibility (UC03 line 5, UC04 line 5).
     * Throws an exception that explains why the team cannot take the incident.
     */
    public void checkEligibility(RescueTeam team, RescueIncident incident) throws TeamAssignmentException {
        if (team == null || incident == null) {
            throw new IllegalArgumentException("Team and incident cannot be null");
        }
        String id = team.getTeamId();

        if (team.getStatus() == TeamStatus.UNAVAILABLE) {
            throw new TeamAssignmentException("Team " + id + " is unavailable");
        }
        if (!team.canTakeIncident()) {
            throw new TeamAssignmentException("Team " + id + " is already at its maximum workload");
        }
        if (!team.getAnimalCategories().contains(incident.getAnimal().getCategory())) {
            throw new TeamAssignmentException("Team " + id + " does not handle "
                    + incident.getAnimal().getCategory() + " rescues");
        }
        List<Skill> missingSkills = new ArrayList<>(incident.getRequiredSkills());
        missingSkills.removeAll(team.getRescueSkills());
        if (!missingSkills.isEmpty()) {
            throw new TeamAssignmentException("Team " + id + " is missing skills: " + missingSkills);
        }
        List<Equipment> missingEquipment = new ArrayList<>(incident.getSpecialRequirements());
        missingEquipment.removeAll(team.getEquipment());
        if (!missingEquipment.isEmpty()) {
            throw new TeamAssignmentException("Team " + id + " is missing equipment: " + missingEquipment);
        }
    }

    public boolean isEligible(RescueTeam team, RescueIncident incident) {
        try {
            checkEligibility(team, incident);
            return true;
        } catch (TeamAssignmentException e) {
            return false;
        }
    }

    /**
     * Returns the eligible teams, ranked by lowest workload ratio,
     * then by the most matching skills (UC03 line 6).
     */
    public List<RescueTeam> findSuitableTeams(RescueIncident incident, List<RescueTeam> teams) {
        List<RescueTeam> eligible = new ArrayList<>();
        for (RescueTeam team : teams) {
            if (isEligible(team, incident)) {
                eligible.add(team);
            }
        }
        eligible.sort(Comparator
                .comparingDouble(RescueTeam::getWorkloadRatio)
                .thenComparing(team -> countMatchingSkills(team, incident), Comparator.reverseOrder()));
        return eligible;
    }

    /**
     * Match Incidents in Parallel (UC03 line 1a): searches for each incident in a separate thread.
     * The teams are only read here, never changed, so the threads can share them safely.
     */
    public Map<RescueIncident, List<RescueTeam>> findSuitableTeamsInParallel(List<RescueIncident> incidents,
                                                                            List<RescueTeam> teams) {
        Map<RescueIncident, List<RescueTeam>> results = new LinkedHashMap<>();
        if (incidents == null || incidents.isEmpty()) {
            return results;
        }
        List<RescueTeam> teamSnapshot = List.copyOf(teams);
        ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);
        try {
            Map<RescueIncident, Future<List<RescueTeam>>> futures = new LinkedHashMap<>();
            for (RescueIncident incident : incidents) {
                Callable<List<RescueTeam>> task = () -> findSuitableTeams(incident, teamSnapshot);
                futures.put(incident, executor.submit(task));
            }
            for (Map.Entry<RescueIncident, Future<List<RescueTeam>>> entry : futures.entrySet()) {
                results.put(entry.getKey(), entry.getValue().get());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Team search was interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Team search failed: " + e.getCause().getMessage(), e);
        } finally {
            executor.shutdown();
        }
        return results;
    }

    private int countMatchingSkills(RescueTeam team, RescueIncident incident) {
        int count = 0;
        for (Skill skill : incident.getRequiredSkills()) {
            if (team.getRescueSkills().contains(skill)) {
                count++;
            }
        }
        return count;
    }
}
