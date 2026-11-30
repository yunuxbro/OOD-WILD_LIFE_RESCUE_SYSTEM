package services;

import model.AnimalCondition;
import model.PriorityLevel;
import model.RescueIncident;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Calculates the priority score (0 to 10) and the priority level of an incident (UC01 line 5).
 *
 * Raw points:
 *   condition         injured 3, trapped 3, abandoned 2, displaced 1
 *   immediate danger  yes 4, no 0
 *   number of animals 1 = 0, 2 to 3 = 1, 4 or more = 2
 *   location risk     0 to 5 (given by the reporter)
 *   animal risk       0 to 5 (from the animal type, see Bird, Mammal, Reptile)
 * The raw total (max 19) is scaled to 0 to 10.
 */
public class PriorityCalculator {

    private static final int MAX_RAW_SCORE = 19;
    private static final int THREAD_COUNT = 4;

    public int calculateScore(RescueIncident incident) {
        if (incident == null) {
            throw new IllegalArgumentException("Incident cannot be null");
        }
        int raw = conditionPoints(incident.getCondition())
                + (incident.isImmediateDanger() ? 4 : 0)
                + animalCountPoints(incident.getNumberOfAnimals())
                + incident.getLocationRisk()
                + incident.getAnimal().getRiskScore();

        return (int) Math.round(raw * 10.0 / MAX_RAW_SCORE);
    }

    /**
     * Turns a score into a level. An animal in immediate danger is never lower than High.
     */
    public PriorityLevel toLevel(int score, boolean immediateDanger) {
        if (score < 0 || score > 10) {
            throw new IllegalArgumentException("Score must be between 0 and 10");
        }
        PriorityLevel level;
        if (score >= 8) {
            level = PriorityLevel.CRITICAL;
        } else if (score >= 6) {
            level = PriorityLevel.HIGH;
        } else if (score >= 4) {
            level = PriorityLevel.MEDIUM;
        } else {
            level = PriorityLevel.LOW;
        }
        if (immediateDanger && (level == PriorityLevel.MEDIUM || level == PriorityLevel.LOW)) {
            level = PriorityLevel.HIGH;
        }
        return level;
    }

    /**
     * Calculates the score and level and stores them on the incident.
     */
    public void assessIncident(RescueIncident incident) {
        int score = calculateScore(incident);
        incident.assignPriority(score, toLevel(score, incident.isImmediateDanger()));
    }

    /**
     * Calculates the priority of many incidents at the same time, one task per incident.
     * Each task changes a different incident, so the tasks do not interfere with each other.
     */
    public void assessAllConcurrently(List<RescueIncident> incidents) {
        if (incidents == null || incidents.isEmpty()) {
            return;
        }
        ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);
        try {
            List<Future<?>> results = new ArrayList<>();
            for (RescueIncident incident : incidents) {
                results.add(executor.submit(() -> assessIncident(incident)));
            }
            for (Future<?> result : results) {
                result.get();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Priority calculation was interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Priority calculation failed: " + e.getCause().getMessage(), e);
        } finally {
            executor.shutdown();
        }
    }

    private int conditionPoints(AnimalCondition condition) {
        return switch (condition) {
            case INJURED, TRAPPED -> 3;
            case ABANDONED -> 2;
            case DISPLACED -> 1;
        };
    }

    private int animalCountPoints(int numberOfAnimals) {
        if (numberOfAnimals >= 4) {
            return 2;
        } else if (numberOfAnimals >= 2) {
            return 1;
        }
        return 0;
    }
}
