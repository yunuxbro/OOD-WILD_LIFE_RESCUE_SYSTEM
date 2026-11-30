package model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RescueTeamTest {

    @Test
    @DisplayName("TC15 New team is Available with workload 0")
    void newTeamIsAvailable() {
        RescueTeam team = TestData.birdTeam("T01", 2);
        assertEquals(TeamStatus.AVAILABLE, team.getStatus());
        assertEquals(0, team.getCurrentWorkload());
    }

    @Test
    @DisplayName("TC16 Invalid team information is rejected")
    void invalidTeamIsRejected() {
        List<AnimalCategory> birds = List.of(AnimalCategory.BIRD);
        List<Skill> skills = List.of(Skill.CLIMBING);
        assertThrows(IllegalArgumentException.class,
                () -> new RescueTeam("", List.of("A"), birds, skills, List.of(), 1));
        assertThrows(IllegalArgumentException.class,
                () -> new RescueTeam("T01", List.of(), birds, skills, List.of(), 1));
        assertThrows(IllegalArgumentException.class,
                () -> new RescueTeam("T01", List.of("A"), List.of(), skills, List.of(), 1));
        assertThrows(IllegalArgumentException.class,
                () -> new RescueTeam("T01", List.of("A"), birds, List.of(), List.of(), 1));
        assertThrows(IllegalArgumentException.class,
                () -> new RescueTeam("T01", List.of("A"), birds, skills, List.of(), 0));
    }

    @Test
    @DisplayName("TC17 Team becomes Assigned at max workload and cannot take more")
    void assignedAtMaximum() {
        RescueTeam team = TestData.birdTeam("T01", 2);
        team.assignIncident();
        assertEquals(TeamStatus.AVAILABLE, team.getStatus());
        team.assignIncident();
        assertEquals(TeamStatus.ASSIGNED, team.getStatus());
        assertFalse(team.canTakeIncident());
        assertThrows(IllegalStateException.class, team::assignIncident);
    }

    @Test
    @DisplayName("TC18 Completing incidents frees capacity; team is Available again at 0")
    void completingReleasesWorkload() {
        RescueTeam team = TestData.birdTeam("T01", 2);
        team.assignIncident();
        team.assignIncident();
        team.completeIncident();
        assertTrue(team.canTakeIncident());
        team.completeIncident();
        assertEquals(TeamStatus.AVAILABLE, team.getStatus());
        assertThrows(IllegalStateException.class, team::completeIncident);
    }

    @Test
    @DisplayName("TC19 Unavailable team cannot take incidents even with spare capacity")
    void unavailableTeamCannotTakeIncidents() {
        RescueTeam team = TestData.birdTeam("T01", 3);
        team.markUnavailable();
        assertFalse(team.canTakeIncident());
        team.markAvailable();
        assertTrue(team.canTakeIncident());
    }

    @Test
    @DisplayName("TC20 Workload ratio is used for ranking")
    void workloadRatio() {
        RescueTeam team = TestData.birdTeam("T01", 4);
        team.assignIncident();
        assertEquals(0.25, team.getWorkloadRatio());
        assertEquals(3, team.getRemainingCapacity());
    }
}
