package model;

import enums.AnimalCondition;
public class Bird extends Animal {
    public Bird(String animalId, AnimalCondition condition) {
        super(animalId, "Bird", condition);
    }
    @Override
    public int getRiskFactor() {
        return 2;
    }
}
