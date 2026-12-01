package model;

import enums.AnimalCondition;

// INHERITANCE: Bird extends Animal, so it gets all the Animal data and methods
public class Bird extends Animal {

    public Bird(String animalId, AnimalCondition condition) {

        // super(...) calls the Animal constructor
        super(animalId, "Bird", condition);
    }

    @Override
    public int getRiskFactor() {
        return 2;
    }
}
