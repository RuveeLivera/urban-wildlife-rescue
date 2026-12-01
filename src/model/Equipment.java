package model;

import exception.InvalidDataException;

public class Equipment {

    private String name;
    private String type;

    // Constructor
    public Equipment(String name, String type)
            throws InvalidDataException {

        if (name == null || name.trim().isEmpty()) {
            throw new InvalidDataException(
                    "Equipment name cannot be empty."
            );
        }

        if (type == null || type.trim().isEmpty()) {
            throw new InvalidDataException(
                    "Equipment type cannot be empty."
            );
        }

        this.name = name.trim();
        this.type = type.trim();
    }

    // Getters
    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    // Setters
    public void setName(String name)
            throws InvalidDataException {

        if (name == null || name.trim().isEmpty()) {
            throw new InvalidDataException(
                    "Equipment name cannot be empty."
            );
        }

        this.name = name.trim();
    }

    public void setType(String type)
            throws InvalidDataException {

        if (type == null || type.trim().isEmpty()) {
            throw new InvalidDataException(
                    "Equipment type cannot be empty."
            );
        }

        this.type = type.trim();
    }

    // Two pieces of equipment are the same if the names match
    // (capital letters are ignored)
    public boolean hasSameName(Equipment other) {
        return name.equalsIgnoreCase(other.getName());
    }

    // Display equipment details
    public void displayEquipment() {

        System.out.println("Equipment Name: " + name);
        System.out.println("Equipment Type: " + type);
    }

    @Override
    public String toString() {
        return name;
    }
}
