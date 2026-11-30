package model;

import java.util.List;

/**
 * The details a reporter enters for a new incident (UC01 line 1), before the system
 * has checked them and given the incident an ID.
 */
public record IncidentRequest(String animalType,
                              AnimalCondition condition,
                              String location,
                              int locationRisk,
                              int numberOfAnimals,
                              boolean immediateDanger,
                              List<Equipment> specialRequirements,
                              String reporterContact) {
}
