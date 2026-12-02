package model;

import enums.AnimalCondition;

public class Reptile extends Animal {

    public Reptile(String animalId, AnimalCondition condition) {

        super(animalId, "Reptile", condition);
    }

    @Override
    public int getRiskFactor() {
        return 3;
    }
}
