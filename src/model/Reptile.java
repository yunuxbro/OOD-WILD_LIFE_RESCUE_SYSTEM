package model;

import java.util.List;

public class Reptile extends Animal {

    @Override
    public int getRiskScore() {
        // Snakes can harm people, and people often kill reptiles out of fear, so the priority is high.
        return 5;
    }

    @Override
    public AnimalCategory getCategory() {
        return AnimalCategory.REPTILE;
    }

    @Override
    public List<Skill> getRequiredSkills() {
        // Snakes can be venomous, so only a team trained in snake handling should go.
        return List.of(Skill.SNAKE_HANDLING);
    }
}
