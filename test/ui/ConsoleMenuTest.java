package ui;

import model.IncidentStatus;
import model.RescueIncident;
import model.TestData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import services.IncidentManager;
import services.PriorityCalculator;
import services.TeamMatcher;
import util.FileManager;
import util.InputHelper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs the menu with typed answers, to check that each role only sees its own options.
 */
class ConsoleMenuTest {

    @TempDir
    Path dataFolder;

    private final PrintStream console = System.out;
    private IncidentManager manager;

    @BeforeEach
    void setUp() throws IOException {
        manager = new IncidentManager(new FileManager(dataFolder.toString()), new PriorityCalculator(),
                new TeamMatcher());
        manager.loadData();
    }

    @AfterEach
    void restoreConsole() {
        System.setOut(console);
    }

    /**
     * Types the answers one per line and returns everything the menu printed.
     */
    private String run(String... answers) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        System.setOut(new PrintStream(output));
        Scanner scanner = new Scanner(String.join("\n", answers) + "\n");
        new ConsoleMenu(manager, new InputHelper(scanner)).run();
        return output.toString();
    }

    @Test
    @DisplayName("TC52 A reporter can report an incident but has no coordinator options")
    void reporterOnlyReports() {
        String output = run("1", "1", "Bird", "1", "Galle Road", "3", "1", "N", "", "0771234567", "Y", "0", "0");

        assertEquals(1, manager.getAllIncidents().size());
        assertTrue(output.contains("INC-001"));
        assertFalse(output.contains("Assign rescue team"));
    }

    @Test
    @DisplayName("TC53 The coordinator can assign a team")
    void coordinatorAssignsTeam() throws Exception {
        manager.registerTeam(TestData.birdTeam("T01", 2));
        RescueIncident incident = manager.reportIncident(TestData.birdRequest());

        run("2", "5", "INC-001", "T01", "Y", "0", "0");

        assertEquals(IncidentStatus.ASSIGNED, incident.getStatus());
    }

    @Test
    @DisplayName("TC54 A rescue team can only update its own incidents")
    void teamUpdatesOwnIncidentsOnly() throws Exception {
        manager.registerTeam(TestData.birdTeam("T01", 2));
        manager.registerTeam(TestData.birdTeam("T02", 2));
        RescueIncident first = manager.reportIncident(TestData.birdRequest());
        RescueIncident second = manager.reportIncident(TestData.birdRequest());
        manager.assignTeam(first.getIncidentId(), "T01");
        manager.assignTeam(second.getIncidentId(), "T02");

        String output = run("3", "t01", "1", "INC-002", "1", "INC-001", "IN_PROGRESS", "0", "0");

        assertTrue(output.contains("ACCESS DENIED"));
        assertEquals(IncidentStatus.IN_PROGRESS, first.getStatus());
        assertEquals(IncidentStatus.ASSIGNED, second.getStatus());
    }

    @Test
    @DisplayName("TC55 An unknown team ID cannot open the rescue team menu")
    void unknownTeamRejected() {
        String output = run("3", "T99", "0");

        assertTrue(output.contains("No team found with ID T99"));
        assertFalse(output.contains("RESCUE TEAM MENU"));
    }
}
