package model;

import enums.AnimalCondition;
import exception.InvalidDataException;

/*
 * ABSTRACTION: Animal is abstract, so we can never write "new Animal(...)".
 * We can only create a Bird, a Mammal or a Reptile.
 */
public abstract class Animal {

    // ENCAPSULATION: the data is private, other classes use the getters
    private String animalId;
    private String animalType;
    private AnimalCondition condition;

    // Constructor
    public Animal(String animalId, String animalType,
                  AnimalCondition condition) {

        this.animalId = animalId;
        this.animalType = animalType;
        this.condition = condition;
    }

    // Getters
    public String getAnimalId() {
        return animalId;
    }

    public String getAnimalType() {
        return animalType;
    }

    public AnimalCondition getCondition() {
        return condition;
    }

    // Abstract method: no body here.
    // Bird, Mammal and Reptile each write their own (POLYMORPHISM)
    public abstract int getRiskFactor();

    // Display animal details
    public void displayDetails() {

        System.out.println("Animal ID: " + animalId);
        System.out.println("Animal Type: " + animalType);
        System.out.println("Condition: " + condition);
        System.out.println("Risk Factor: " + getRiskFactor());
    }

    // Create a Bird, Mammal or Reptile from text such as "bird" and "injured"
    public static Animal create(String type, String animalId,
                                String conditionText)
            throws InvalidDataException {

        AnimalCondition condition;

        try {
            condition = AnimalCondition.valueOf(
                    conditionText.trim().toUpperCase());
        } catch (Exception e) {
            throw new InvalidDataException(
                    "Invalid condition: '" + conditionText
                            + "'. Use injured, trapped, displaced or abandoned"
            );
        }

        return create(type, animalId, condition);
    }

    // Create a Bird, Mammal or Reptile
    public static Animal create(String type, String animalId,
                                AnimalCondition condition)
            throws InvalidDataException {

        String fixedType = checkType(type);

        if (fixedType.equals("Bird")) {
            return new Bird(animalId, condition);
        }
        else if (fixedType.equals("Mammal")) {
            return new Mammal(animalId, condition);
        }
        else {
            return new Reptile(animalId, condition);
        }
    }

    // Returns "Bird", "Mammal" or "Reptile".
    // Any other animal type throws an exception.
    public static String checkType(String type)
            throws InvalidDataException {

        if (type != null) {

            String text = type.trim();

            if (text.equalsIgnoreCase("bird")) {
                return "Bird";
            }
            if (text.equalsIgnoreCase("mammal")) {
                return "Mammal";
            }
            if (text.equalsIgnoreCase("reptile")) {
                return "Reptile";
            }
        }

        throw new InvalidDataException(
                "Invalid animal type: '" + type
                        + "'. Valid types are Bird, Mammal and Reptile"
        );
    }

    @Override
    public String toString() {
        return animalType + " (" + condition + ")";
    }
}
