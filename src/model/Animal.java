package model;

public abstract class Animal {

    /**
     * Gives a score from 0 to 5 that adds extra priority to a rescue, based on how much
     * danger this type of animal faces and how much danger it causes to people.
     */
    public abstract int getRiskScore();
    public abstract AnimalCategory getCategory();
}
