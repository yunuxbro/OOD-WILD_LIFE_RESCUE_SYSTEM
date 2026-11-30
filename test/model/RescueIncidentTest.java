package model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RescueIncidentTest {

    @Test
    @DisplayName("TC04 New incident starts as Pending Assignment with no team")
    void newIncidentIsPending() {
        RescueIncident incident = TestData.injuredBird("INC-001");
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertNull(incident.getAssignedTeam());
        assertNotNull(incident.getLastUpdate());
    }

    @Test
    @DisplayName("TC05 Missing location is rejected")
    void missingLocationIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RescueIncident("INC-001", new Bird(),
                AnimalCondition.INJURED, "  ", 3, 1, false, List.of(), "0771234567"));
    }

    @Test
    @DisplayName("TC06 Animal count below 1 and location risk outside 0-5 are rejected")
    void invalidNumbersAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RescueIncident("INC-001", new Bird(),
                AnimalCondition.INJURED, "Galle Road", 3, 0, false, List.of(), "0771234567"));
        assertThrows(IllegalArgumentException.class, () -> new RescueIncident("INC-001", new Bird(),
                AnimalCondition.INJURED, "Galle Road", 6, 1, false, List.of(), "0771234567"));
    }

    @Test
    @DisplayName("TC07 Missing reporter contact is rejected")
    void missingContactIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RescueIncident("INC-001", new Bird(),
                AnimalCondition.INJURED, "Galle Road", 3, 1, false, List.of(), ""));
    }

    @Test
    @DisplayName("TC08 Status follows Assigned -> In Progress -> Completed")
    void validStatusOrder() {
        RescueIncident incident = TestData.injuredBird("INC-001");
        incident.assignTeam(TestData.birdTeam("T01", 2));
        incident.updateStatus(IncidentStatus.IN_PROGRESS);
        incident.updateStatus(IncidentStatus.COMPLETED);
        assertEquals(IncidentStatus.COMPLETED, incident.getStatus());
    }

    @Test
    @DisplayName("TC09 Invalid status changes are blocked (skip a step, go back, change after Completed)")
    void invalidStatusChangesAreBlocked() {
        RescueIncident incident = TestData.injuredBird("INC-001");
        assertThrows(IllegalStateException.class, () -> incident.updateStatus(IncidentStatus.COMPLETED));

        incident.assignTeam(TestData.birdTeam("T01", 2));
        incident.updateStatus(IncidentStatus.IN_PROGRESS);
        assertThrows(IllegalStateException.class, () -> incident.updateStatus(IncidentStatus.ASSIGNED));

        incident.updateStatus(IncidentStatus.COMPLETED);
        assertThrows(IllegalStateException.class, () -> incident.updateStatus(IncidentStatus.IN_PROGRESS));
    }

    @Test
    @DisplayName("TC10 An incident cannot be assigned a second team")
    void cannotAssignTwice() {
        RescueIncident incident = TestData.injuredBird("INC-001");
        RescueTeam first = TestData.birdTeam("T01", 2);
        incident.assignTeam(first);
        assertThrows(IllegalStateException.class, () -> incident.assignTeam(TestData.birdTeam("T02", 2)));
        assertSame(first, incident.getAssignedTeam());
    }

    @Test
    @DisplayName("TC11 Priority score must be 0-10 and level cannot be null")
    void priorityValidation() {
        RescueIncident incident = TestData.injuredBird("INC-001");
        assertThrows(IllegalArgumentException.class, () -> incident.assignPriority(11, PriorityLevel.HIGH));
        assertThrows(IllegalArgumentException.class, () -> incident.assignPriority(5, null));
        incident.assignPriority(7, PriorityLevel.HIGH);
        assertEquals(7, incident.getPriorityScore());
        assertEquals(PriorityLevel.HIGH, incident.getPriorityLevel());
    }

    @Test
    @DisplayName("TC12 Injured animals also need first aid skills")
    void injuredNeedsFirstAid() {
        assertTrue(TestData.injuredBird("INC-001").getRequiredSkills().contains(Skill.ANIMAL_FIRST_AID));
        assertEquals(List.of(Skill.SNAKE_HANDLING), TestData.trappedSnake("INC-002").getRequiredSkills());
    }

    @Test
    @DisplayName("TC13 Special requirements list cannot be changed from outside")
    void requirementsAreCopied() {
        List<Equipment> list = new ArrayList<>(List.of(Equipment.LADDER));
        RescueIncident incident = new RescueIncident("INC-001", new Bird(), AnimalCondition.INJURED,
                "Galle Road", 3, 1, false, list, "0771234567");
        list.add(Equipment.NET);
        assertEquals(List.of(Equipment.LADDER), incident.getSpecialRequirements());
        assertThrows(UnsupportedOperationException.class,
                () -> incident.getSpecialRequirements().add(Equipment.NET));
    }

    @Test
    @DisplayName("TC14 restoreState rejects a pending incident with a team and an active one without")
    void restoreStateValidation() {
        RescueIncident incident = TestData.injuredBird("INC-001");
        LocalDateTime time = LocalDateTime.now();
        assertThrows(IllegalArgumentException.class,
                () -> incident.restoreState(IncidentStatus.PENDING_ASSIGNMENT, TestData.birdTeam("T01", 1), time));
        assertThrows(IllegalArgumentException.class,
                () -> incident.restoreState(IncidentStatus.ASSIGNED, null, time));
    }
}
