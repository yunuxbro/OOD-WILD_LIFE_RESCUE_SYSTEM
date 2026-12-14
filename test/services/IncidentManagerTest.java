package services;

import exception.DuplicateTeamException;
import exception.InvalidAnimalTypeException;
import exception.TeamAssignmentException;
import model.AnimalCondition;
import model.Equipment;
import model.IncidentRequest;
import model.IncidentStatus;
import model.RescueIncident;
import model.RescueTeam;
import model.TeamStatus;
import model.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import util.FileManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IncidentManagerTest {

    @TempDir
    Path dataFolder;

    private IncidentManager manager;

    @BeforeEach
    void setUp() throws IOException {
        manager = newManager();
        manager.loadData();
    }

    private IncidentManager newManager() {
        return new IncidentManager(new FileManager(dataFolder.toString()), new PriorityCalculator(), new TeamMatcher());
    }

    @Test
    @DisplayName("TC36 Reporting an incident gives INC-001, a priority, Pending status, and saves it")
    void reportIncidentSavesToFile() throws Exception {
        RescueIncident incident = manager.reportIncident(TestData.birdRequest());

        assertEquals("INC-001", incident.getIncidentId());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertTrue(incident.getPriorityLevel() != null);
        String csv = Files.readString(dataFolder.resolve("incidents.csv"));
        assertTrue(csv.contains("INC-001,Bird,INJURED"));
    }

    @Test
    @DisplayName("TC37 Invalid animal type is not stored")
    void invalidAnimalNotStored() {
        IncidentRequest fish = new IncidentRequest("Fish", AnimalCondition.DISPLACED, "Lake", 1, 1, false,
                List.of(), "0771234567");
        assertThrows(InvalidAnimalTypeException.class, () -> manager.reportIncident(fish));
        assertTrue(manager.getAllIncidents().isEmpty());
    }

    @Test
    @DisplayName("TC38 50 reports at the same time all get unique IDs (thread safety)")
    void concurrentReportsGetUniqueIds() {
        List<IncidentRequest> requests = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            requests.add(TestData.birdRequest());
        }
        List<String> results = manager.reportIncidentsConcurrently(requests);

        assertEquals(50, results.size());
        Set<String> ids = new HashSet<>();
        for (RescueIncident incident : manager.getAllIncidents()) {
            ids.add(incident.getIncidentId());
        }
        assertEquals(50, ids.size());
        assertTrue(ids.contains("INC-001") && ids.contains("INC-050"));
    }

    @Test
    @DisplayName("TC39 Duplicate team ID is rejected")
    void duplicateTeamRejected() throws Exception {
        manager.registerTeam(TestData.birdTeam("T01", 2));
        assertThrows(DuplicateTeamException.class, () -> manager.registerTeam(TestData.birdTeam("t01", 3)));
        assertEquals(1, manager.getTeams().size());
    }

    @Test
    @DisplayName("TC40 Assigning links the team, sets Assigned and increases workload")
    void assignTeamUpdatesBoth() throws Exception {
        RescueTeam team = TestData.birdTeam("T01", 1);
        manager.registerTeam(team);
        RescueIncident incident = manager.reportIncident(TestData.birdRequest());

        manager.assignTeam(incident.getIncidentId(), "T01");

        assertEquals(IncidentStatus.ASSIGNED, incident.getStatus());
        assertSame(team, incident.getAssignedTeam());
        assertEquals(1, team.getCurrentWorkload());
        assertEquals(TeamStatus.ASSIGNED, team.getStatus());
    }

    @Test
    @DisplayName("TC41 Assigning an unsuitable or unavailable team is rejected and nothing changes")
    void unsuitableAssignmentRejected() throws Exception {
        manager.registerTeam(TestData.reptileTeam("T03", 2));
        RescueTeam birds = TestData.birdTeam("T01", 2);
        manager.registerTeam(birds);
        manager.setTeamAvailability("T01", false);
        RescueIncident incident = manager.reportIncident(TestData.birdRequest());

        assertThrows(TeamAssignmentException.class, () -> manager.assignTeam(incident.getIncidentId(), "T03"));
        assertThrows(TeamAssignmentException.class, () -> manager.assignTeam(incident.getIncidentId(), "T01"));
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertEquals(0, birds.getCurrentWorkload());
    }

    @Test
    @DisplayName("TC42 Completing an incident releases the team workload")
    void completingReleasesTeam() throws Exception {
        RescueTeam team = TestData.birdTeam("T01", 1);
        manager.registerTeam(team);
        RescueIncident incident = manager.reportIncident(TestData.birdRequest());
        manager.assignTeam(incident.getIncidentId(), "T01");

        manager.updateIncidentStatus(incident.getIncidentId(), IncidentStatus.IN_PROGRESS, null);
        manager.updateIncidentStatus(incident.getIncidentId(), IncidentStatus.COMPLETED, "T01");

        assertEquals(IncidentStatus.COMPLETED, incident.getStatus());
        assertEquals(0, team.getCurrentWorkload());
        assertEquals(TeamStatus.AVAILABLE, team.getStatus());
    }

    @Test
    @DisplayName("TC43 A team cannot update an incident that is not assigned to it")
    void otherTeamAccessDenied() throws Exception {
        manager.registerTeam(TestData.birdTeam("T01", 2));
        manager.registerTeam(TestData.birdTeam("T02", 2));
        RescueIncident incident = manager.reportIncident(TestData.birdRequest());
        manager.assignTeam(incident.getIncidentId(), "T01");

        assertThrows(IllegalStateException.class,
                () -> manager.updateIncidentStatus(incident.getIncidentId(), IncidentStatus.IN_PROGRESS, "T02"));
        assertEquals(IncidentStatus.ASSIGNED, incident.getStatus());
    }

    @Test
    @DisplayName("TC44 If saving fails, the assignment is rolled back in memory")
    void failedSaveRollsBack() throws Exception {
        RescueTeam team = TestData.birdTeam("T01", 1);
        manager.registerTeam(team);
        RescueIncident incident = manager.reportIncident(TestData.birdRequest());

        // replace the incidents file with a folder so the next save fails
        Path file = dataFolder.resolve("incidents.csv");
        Files.delete(file);
        Files.createDirectory(file);

        assertThrows(IOException.class, () -> manager.assignTeam(incident.getIncidentId(), "T01"));
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertNull(incident.getAssignedTeam());
        assertEquals(0, team.getCurrentWorkload());
        assertEquals(TeamStatus.AVAILABLE, team.getStatus());
    }

    @Test
    @DisplayName("TC45 Saved data is loaded back with the same status, team and workload")
    void dataSurvivesRestart() throws Exception {
        manager.registerTeam(TestData.birdTeam("T01", 2));
        RescueIncident first = manager.reportIncident(TestData.birdRequest());
        manager.reportIncident(new IncidentRequest("Bird", AnimalCondition.TRAPPED, "No 5, Temple Road", 2, 1,
                true, List.of(Equipment.NET), "0771234567"));
        manager.assignTeam(first.getIncidentId(), "T01");

        IncidentManager restarted = newManager();
        List<String> warnings = restarted.loadData();

        assertTrue(warnings.isEmpty(), warnings.toString());
        assertEquals(2, restarted.getAllIncidents().size());
        RescueIncident loaded = restarted.findIncident("INC-001").orElseThrow();
        assertEquals(IncidentStatus.ASSIGNED, loaded.getStatus());
        assertEquals("T01", loaded.getAssignedTeam().getTeamId());
        assertEquals(1, restarted.findTeam("T01").orElseThrow().getCurrentWorkload());
        assertEquals("No 5, Temple Road", restarted.findIncident("INC-002").orElseThrow().getLocation());
        assertEquals("INC-003", restarted.reportIncident(TestData.birdRequest()).getIncidentId());
    }

    @Test
    @DisplayName("TC46 Pending queue puts immediate danger first, then highest score")
    void pendingQueueOrder() throws Exception {
        manager.reportIncident(TestData.birdRequest()); // INC-001, no danger
        manager.reportIncident(new IncidentRequest("Bird", AnimalCondition.DISPLACED, "Park", 0, 1, true,
                List.of(), "0771234567")); // INC-002, danger but low score

        assertEquals("INC-002", manager.getPendingQueue().get(0).getIncidentId());
    }

    @Test
    @DisplayName("TC51 A pending incident cannot be set to Assigned without a team")
    void pendingIncidentNeedsTeam() throws Exception {
        RescueIncident incident = manager.reportIncident(TestData.birdRequest());

        assertThrows(IllegalStateException.class,
                () -> manager.updateIncidentStatus(incident.getIncidentId(), IncidentStatus.ASSIGNED, null));
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
    }
}
