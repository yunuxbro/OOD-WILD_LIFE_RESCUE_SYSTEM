package model;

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
}
