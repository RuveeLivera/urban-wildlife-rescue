package model;
import enums.AnimalCondition;
public class Mammal extends Animal {

    public Mammal(String animalId, AnimalCondition condition) {
        super(animalId, "Mammal", condition);
    }

    @Override
    public int getRiskFactor() {
        return 4;
    }
}
