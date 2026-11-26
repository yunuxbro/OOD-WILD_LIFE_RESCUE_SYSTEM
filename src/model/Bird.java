package model;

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
}