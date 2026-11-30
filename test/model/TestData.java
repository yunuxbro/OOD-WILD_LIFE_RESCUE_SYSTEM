package model;

import java.util.List;

/**
 * Ready-made objects shared by the test classes, so each test only shows what it changes.
 */
public final class TestData {

    private TestData() {
    }

    public static RescueIncident injuredBird(String id) {
        return new RescueIncident(id, new Bird(), AnimalCondition.INJURED, "Galle Road", 3, 1, false,
                List.of(Equipment.LADDER), "0771234567");
    }

    public static RescueIncident trappedSnake(String id) {
        return new RescueIncident(id, new Reptile(), AnimalCondition.TRAPPED, "Borella drain", 4, 1, true,
                List.of(Equipment.SNAKE_HOOK), "0771234567");
    }

    public static RescueIncident abandonedDog(String id) {
        return new RescueIncident(id, new Mammal(), AnimalCondition.ABANDONED, "Bus stand", 2, 1, false,
                List.of(Equipment.ANIMAL_CARRIER), "0771234567");
    }

    public static RescueTeam birdTeam(String id, int max) {
        return new RescueTeam(id, List.of("Kasun"), List.of(AnimalCategory.BIRD),
                List.of(Skill.BIRD_HANDLING, Skill.ANIMAL_FIRST_AID, Skill.CLIMBING),
                List.of(Equipment.LADDER, Equipment.NET), max);
    }

    public static RescueTeam reptileTeam(String id, int max) {
        return new RescueTeam(id, List.of("Chamara"), List.of(AnimalCategory.REPTILE),
                List.of(Skill.SNAKE_HANDLING), List.of(Equipment.SNAKE_HOOK, Equipment.REPTILE_BOX), max);
    }

    public static IncidentRequest birdRequest() {
        return new IncidentRequest("Bird", AnimalCondition.INJURED, "Galle Road", 3, 1, false,
                List.of(Equipment.LADDER), "0771234567");
    }
}
