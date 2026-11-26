package model;

import java.util.List;

public class Bird extends Animal {

    @Override
    public int getRiskScore() {
        // Birds mostly escape danger by flying, so fewer of them are at risk than other animals.
        return 2;
    }

    @Override
    public AnimalCategory getCategory() {
        return AnimalCategory.BIRD;
    }

    @Override
    public List<Skill> getRequiredSkills() {
        // Birds are fragile, so the team must know how to hold them without hurting the wings.
        return List.of(Skill.BIRD_HANDLING);
    }
}
