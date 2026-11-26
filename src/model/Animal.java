package model;

import exception.InvalidAnimalTypeException;

import java.util.List;

public abstract class Animal {

    /**
     * Creates the correct animal object from the type text entered by a user or read from a CSV file.
     * Only Bird, Mammal and Reptile are supported (UC01 line 3a).
     */
    public static Animal fromType(String type) throws InvalidAnimalTypeException {
        if (type == null || type.isBlank()) {
            throw new InvalidAnimalTypeException("Animal type cannot be empty");
        }
        return switch (type.trim().toUpperCase()) {
            case "BIRD" -> new Bird();
            case "MAMMAL" -> new Mammal();
            case "REPTILE" -> new Reptile();
            default -> throw new InvalidAnimalTypeException(
                    "Invalid animal type: " + type + " (use Bird, Mammal or Reptile)");
        };
    }

    /**
     * Gives a score from 0 to 5 that adds extra priority to a rescue, based on how much
     * danger this type of animal faces and how much danger it causes to people.
     */
    public abstract int getRiskScore();
    public abstract AnimalCategory getCategory();

    /**
     * Gives the rescue skills a team needs to safely handle this type of animal.
     */
    public abstract List<Skill> getRequiredSkills();

    /**
     * Gives the readable name of the animal type, e.g. "Bird".
     */
    public String getTypeName() {
        return getClass().getSimpleName();
    }
}
