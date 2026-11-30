package services;

import exception.TeamAssignmentException;
import model.AnimalCategory;
import model.Equipment;
import model.RescueIncident;
import model.RescueTeam;
import model.Skill;
import model.TestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamMatcherTest {

    private final TeamMatcher matcher = new TeamMatcher();
    private final RescueIncident bird = TestData.injuredBird("INC-001");

    @Test
    @DisplayName("TC27 A matching team passes the eligibility check")
    void matchingTeamIsEligible() {
        assertDoesNotThrow(() -> matcher.checkEligibility(TestData.birdTeam("T01", 2), bird));
    }

    @Test
    @DisplayName("TC28 Unavailable team is rejected")
    void unavailableTeamRejected() {
        RescueTeam team = TestData.birdTeam("T01", 2);
        team.markUnavailable();
        TeamAssignmentException e = assertThrows(TeamAssignmentException.class,
                () -> matcher.checkEligibility(team, bird));
        assertTrue(e.getMessage().contains("unavailable"));
    }

    @Test
    @DisplayName("TC29 Team at maximum workload is rejected")
    void fullTeamRejected() {
        RescueTeam team = TestData.birdTeam("T01", 1);
        team.assignIncident();
        assertThrows(TeamAssignmentException.class, () -> matcher.checkEligibility(team, bird));
    }

    @Test
    @DisplayName("TC30 Team for a different animal category is rejected")
    void wrongCategoryRejected() {
        assertThrows(TeamAssignmentException.class,
                () -> matcher.checkEligibility(TestData.reptileTeam("T03", 2), bird));
    }

    @Test
    @DisplayName("TC31 Team without the required equipment is rejected")
    void missingEquipmentRejected() {
        RescueTeam noLadder = new RescueTeam("T01", List.of("A"), List.of(AnimalCategory.BIRD),
                List.of(Skill.BIRD_HANDLING, Skill.ANIMAL_FIRST_AID), List.of(Equipment.NET), 2);
        TeamAssignmentException e = assertThrows(TeamAssignmentException.class,
                () -> matcher.checkEligibility(noLadder, bird));
        assertTrue(e.getMessage().contains("LADDER"));
    }

    @Test
    @DisplayName("TC32 Team without the required skills is rejected")
    void missingSkillRejected() {
        RescueTeam noFirstAid = new RescueTeam("T01", List.of("A"), List.of(AnimalCategory.BIRD),
                List.of(Skill.BIRD_HANDLING), List.of(Equipment.LADDER), 2);
        TeamAssignmentException e = assertThrows(TeamAssignmentException.class,
                () -> matcher.checkEligibility(noFirstAid, bird));
        assertTrue(e.getMessage().contains("ANIMAL_FIRST_AID"));
    }

    @Test
    @DisplayName("TC33 Eligible teams are ranked by lowest workload ratio")
    void rankedByWorkloadRatio() {
        RescueTeam busy = TestData.birdTeam("T01", 2);
        busy.assignIncident(); // 1/2 = 0.50
        RescueTeam quiet = TestData.birdTeam("T02", 4);
        quiet.assignIncident(); // 1/4 = 0.25
        RescueTeam reptiles = TestData.reptileTeam("T03", 2);

        List<RescueTeam> result = matcher.findSuitableTeams(bird, List.of(busy, reptiles, quiet));
        assertEquals(List.of(quiet, busy), result);
    }

    @Test
    @DisplayName("TC34 No eligible team gives an empty list (incident stays pending)")
    void noEligibleTeam() {
        assertTrue(matcher.findSuitableTeams(bird, List.of(TestData.reptileTeam("T03", 2))).isEmpty());
    }

    @Test
    @DisplayName("TC35 Parallel matching gives the same results as single matching")
    void parallelMatchesSingle() {
        List<RescueTeam> teams = List.of(TestData.birdTeam("T01", 2), TestData.reptileTeam("T03", 2));
        List<RescueIncident> incidents = List.of(TestData.injuredBird("INC-001"),
                TestData.trappedSnake("INC-002"), TestData.abandonedDog("INC-003"));

        Map<RescueIncident, List<RescueTeam>> parallel = matcher.findSuitableTeamsInParallel(incidents, teams);
        assertEquals(3, parallel.size());
        for (RescueIncident incident : incidents) {
            assertEquals(matcher.findSuitableTeams(incident, teams), parallel.get(incident));
        }
    }
}
