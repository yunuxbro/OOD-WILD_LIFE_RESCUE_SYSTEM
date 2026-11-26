package model;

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
}
