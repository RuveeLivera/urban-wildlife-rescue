package model;

import enums.AnimalCondition;

// INHERITANCE: Mammal extends Animal. Mammals are bigger, so the risk is higher
public class Mammal extends Animal {

    public Mammal(String animalId, AnimalCondition condition) {

        super(animalId, "Mammal", condition);
    }

    @Override
    public int getRiskFactor() {
        return 4;
    }
}
