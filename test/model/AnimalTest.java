package model;

import exception.InvalidAnimalTypeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AnimalTest {

    @Test
    @DisplayName("TC01 Valid animal types create the correct subclass (any letter case)")
    void fromTypeCreatesCorrectSubclass() throws InvalidAnimalTypeException {
        assertInstanceOf(Bird.class, Animal.fromType("Bird"));
        assertInstanceOf(Mammal.class, Animal.fromType("mammal"));
        assertInstanceOf(Reptile.class, Animal.fromType("  REPTILE "));
    }

    @Test
    @DisplayName("TC02 Unsupported or empty animal type is rejected")
    void invalidTypeIsRejected() {
        assertThrows(InvalidAnimalTypeException.class, () -> Animal.fromType("Fish"));
        assertThrows(InvalidAnimalTypeException.class, () -> Animal.fromType(""));
        assertThrows(InvalidAnimalTypeException.class, () -> Animal.fromType(null));
    }

    @Test
    @DisplayName("TC03 Polymorphism: each animal type gives its own risk, category and skills")
    void subclassesOverrideBehaviour() {
        List<Animal> animals = List.of(new Bird(), new Mammal(), new Reptile());
        int[] expectedRisk = {2, 4, 5};
        AnimalCategory[] expectedCategory = {AnimalCategory.BIRD, AnimalCategory.MAMMAL, AnimalCategory.REPTILE};
        Skill[] expectedSkill = {Skill.BIRD_HANDLING, Skill.ANIMAL_TRANSPORT, Skill.SNAKE_HANDLING};

        for (int i = 0; i < animals.size(); i++) {
            Animal animal = animals.get(i);
            assertEquals(expectedRisk[i], animal.getRiskScore());
            assertEquals(expectedCategory[i], animal.getCategory());
            assertEquals(List.of(expectedSkill[i]), animal.getRequiredSkills());
        }
    }
}
