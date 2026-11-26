package model;

import java.util.List;

public class Mammal extends Animal {

    @Override
    public int getRiskScore() {
        // Dogs and cats are often on the streets, so they can be hurt by vehicles and may also harm people.
        return 4;
    }

    @Override
    public AnimalCategory getCategory() {
        return AnimalCategory.MAMMAL;
    }

    @Override
    public List<Skill> getRequiredSkills() {
        // Stray dogs and cats can bite or run, so the team must be able to secure and transport them.
        return List.of(Skill.ANIMAL_TRANSPORT);
    }
}
