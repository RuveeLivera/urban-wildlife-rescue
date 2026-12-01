package model;

import enums.AnimalCondition;

// INHERITANCE: Reptile extends Animal
public class Reptile extends Animal {

    public Reptile(String animalId, AnimalCondition condition) {

        super(animalId, "Reptile", condition);
    }

    @Override
    public int getRiskFactor() {
        return 3;
    }
}
