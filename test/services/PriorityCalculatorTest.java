package services;

import model.AnimalCondition;
import model.Bird;
import model.PriorityLevel;
import model.RescueIncident;
import model.TestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PriorityCalculatorTest {

    private final PriorityCalculator calculator = new PriorityCalculator();

    @Test
    @DisplayName("TC21 Trapped snake in immediate danger is Critical")
    void trappedSnakeIsCritical() {
        RescueIncident incident = TestData.trappedSnake("INC-001");
        calculator.assessIncident(incident);
        // raw = trapped 3 + danger 4 + one animal 0 + location 4 + reptile 5 = 16 -> 16 * 10 / 19 = 8
        assertEquals(8, incident.getPriorityScore());
        assertEquals(PriorityLevel.CRITICAL, incident.getPriorityLevel());
    }

    @Test
    @DisplayName("TC22 Injured bird at medium-risk location is Medium")
    void injuredBirdIsMedium() {
        RescueIncident incident = TestData.injuredBird("INC-001");
        calculator.assessIncident(incident);
        // raw = injured 3 + no danger 0 + one animal 0 + location 3 + bird 2 = 8 -> 4
        assertEquals(4, incident.getPriorityScore());
        assertEquals(PriorityLevel.MEDIUM, incident.getPriorityLevel());
    }

    @Test
    @DisplayName("TC23 Displaced bird at a safe location is Low")
    void displacedBirdIsLow() {
        RescueIncident incident = new RescueIncident("INC-001", new Bird(), AnimalCondition.DISPLACED,
                "Park", 0, 1, false, List.of(), "0771234567");
        calculator.assessIncident(incident);
        assertEquals(PriorityLevel.LOW, incident.getPriorityLevel());
    }

    @Test
    @DisplayName("TC24 Immediate danger is never lower than High")
    void dangerIsAtLeastHigh() {
        RescueIncident incident = new RescueIncident("INC-001", new Bird(), AnimalCondition.DISPLACED,
                "Park", 0, 1, true, List.of(), "0771234567");
        calculator.assessIncident(incident);
        assertEquals(4, incident.getPriorityScore());
        assertEquals(PriorityLevel.HIGH, incident.getPriorityLevel());
    }

    @Test
    @DisplayName("TC25 Level boundaries: 8 Critical, 6 High, 4 Medium, 3 Low; invalid score rejected")
    void levelBoundaries() {
        assertEquals(PriorityLevel.CRITICAL, calculator.toLevel(8, false));
        assertEquals(PriorityLevel.HIGH, calculator.toLevel(7, false));
        assertEquals(PriorityLevel.HIGH, calculator.toLevel(6, false));
        assertEquals(PriorityLevel.MEDIUM, calculator.toLevel(4, false));
        assertEquals(PriorityLevel.LOW, calculator.toLevel(3, false));
        assertThrows(IllegalArgumentException.class, () -> calculator.toLevel(11, false));
    }

    @Test
    @DisplayName("TC26 Concurrent calculation gives the same results as one by one")
    void concurrentMatchesSequential() {
        List<RescueIncident> concurrent = new ArrayList<>();
        List<RescueIncident> sequential = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            String id = String.format("INC-%03d", i);
            RescueIncident a = i % 3 == 0 ? TestData.trappedSnake(id)
                    : i % 3 == 1 ? TestData.injuredBird(id) : TestData.abandonedDog(id);
            RescueIncident b = i % 3 == 0 ? TestData.trappedSnake(id)
                    : i % 3 == 1 ? TestData.injuredBird(id) : TestData.abandonedDog(id);
            concurrent.add(a);
            sequential.add(b);
        }
        calculator.assessAllConcurrently(concurrent);
        sequential.forEach(calculator::assessIncident);

        for (int i = 0; i < 30; i++) {
            assertEquals(sequential.get(i).getPriorityScore(), concurrent.get(i).getPriorityScore());
            assertEquals(sequential.get(i).getPriorityLevel(), concurrent.get(i).getPriorityLevel());
        }
    }
}
