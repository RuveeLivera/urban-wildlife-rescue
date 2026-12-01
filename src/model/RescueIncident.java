package model;

import enums.IncidentStatus;
import enums.LocationRisk;
import enums.PriorityCategory;
import exception.InvalidDataException;

import java.util.ArrayList;
import java.util.List;

public class RescueIncident {

    private String incidentId;
    private int animalCount;
    private String location;

    private LocationRisk locationRisk;

    private boolean immediateDanger;

    private List<String> requiredSkills;
    private List<Equipment> requiredEquipment;
    private String reporterContact;

    private int priorityScore;
    private PriorityCategory priority;
    private IncidentStatus status;

    private String assignedTeamId;

    // An incident owns its animals (composition)
    private List<Animal> animals;

    // Constructor: a wrong incident is rejected with InvalidDataException
    public RescueIncident(
            String incidentId,
            List<Animal> animals,
            String location,
            LocationRisk locationRisk,
            boolean immediateDanger,
            List<String> requiredSkills,
            List<Equipment> requiredEquipment,
            String reporterContact) throws InvalidDataException {

        // Input validation
        if (incidentId == null || incidentId.trim().isEmpty()) {
            throw new InvalidDataException(
                    "Incident ID cannot be empty."
            );
        }

        if (animals == null || animals.isEmpty()) {
            throw new InvalidDataException(
                    "An incident needs at least one animal."
            );
        }

        if (location == null || location.trim().isEmpty()) {
            throw new InvalidDataException(
                    "Location cannot be empty."
            );
        }

        if (locationRisk == null) {
            throw new InvalidDataException(
                    "Location risk is required."
            );
        }

        if (reporterContact == null || reporterContact.trim().isEmpty()) {
            throw new InvalidDataException(
                    "Reporter contact details are required."
            );
        }

        this.incidentId = incidentId.trim();
        this.animals = new ArrayList<>(animals);
        this.animalCount = animals.size();
        this.location = location.trim();
        this.locationRisk = locationRisk;
        this.immediateDanger = immediateDanger;

        this.requiredSkills =
                requiredSkills == null
                        ? new ArrayList<>()
                        : new ArrayList<>(requiredSkills);

        this.requiredEquipment =
                requiredEquipment == null
                        ? new ArrayList<>()
                        : new ArrayList<>(requiredEquipment);

        this.reporterContact = reporterContact.trim();

        // A new incident starts like this
        this.priorityScore = 0;
        this.priority = PriorityCategory.LOW;
        this.status = IncidentStatus.REPORTED;
        this.assignedTeamId = null;
    }

    // ---------- Methods from the class diagram ----------

    public String getIncidentId() {
        return incidentId;
    }

    public void setPriority(int score, PriorityCategory category) {

        if (category == null) {
            throw new IllegalArgumentException(
                    "Priority cannot be null."
            );
        }

        this.priorityScore = score;
        this.priority = category;
    }

    // Stores the ID of the team (use null to remove the team)
    public void assignTeam(String teamId) {
        this.assignedTeamId = teamId;
    }

    public void setStatus(IncidentStatus status) {

        if (status == null) {
            throw new IllegalArgumentException(
                    "Status cannot be null."
            );
        }

        this.status = status;
    }

    // True while the incident is still waiting for a team
    public boolean isPending() {

        return status == IncidentStatus.REPORTED
                || status == IncidentStatus.PENDING_ASSIGNMENT;
    }

    // ---------- Getters ----------

    public int getAnimalCount() {
        return animalCount;
    }

    public String getLocation() {
        return location;
    }

    public LocationRisk getLocationRisk() {
        return locationRisk;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public List<String> getRequiredSkills() {
        return new ArrayList<>(requiredSkills);
    }

    public List<Equipment> getRequiredEquipment() {
        return new ArrayList<>(requiredEquipment);
    }

    public String getReporterContact() {
        return reporterContact;
    }

    public int getPriorityScore() {
        return priorityScore;
    }

    public PriorityCategory getPriority() {
        return priority;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public String getAssignedTeamId() {
        return assignedTeamId;
    }

    public List<Animal> getAnimals() {
        return new ArrayList<>(animals);
    }

    // All animals in one incident are the same kind,
    // so the first animal tells us the type and the condition
    public Animal getFirstAnimal() {
        return animals.get(0);
    }

    public boolean isCompleted() {
        return status == IncidentStatus.COMPLETED;
    }

    // Display incident details
    public void displayIncident() {

        System.out.println("\n========== INCIDENT DETAILS ==========");

        System.out.println("Incident ID: " + incidentId);
        System.out.println("Animal: " + getFirstAnimal().getAnimalType()
                + " x" + animalCount);
        System.out.println("Condition: " + getFirstAnimal().getCondition());
        System.out.println("Location: " + location);
        System.out.println("Location Risk: " + locationRisk);

        System.out.println("Immediate Danger: " + immediateDanger);
        System.out.println("Contact: " + reporterContact);

        System.out.println("Priority Score: " + priorityScore);
        System.out.println("Priority: " + priority);
        System.out.println("Status: " + status);

        System.out.println("Assigned Team: "
                + (assignedTeamId == null ? "none" : assignedTeamId));

        System.out.println("Required Skills: " + requiredSkills);
        System.out.println("Required Equipment: " + requiredEquipment);

        System.out.println("======================================");
    }

    @Override
    public String toString() {

        return incidentId + " | " + getFirstAnimal().getAnimalType()
                + " x" + animalCount + " | " + location + " | "
                + priority + " (" + priorityScore + ") | " + status;
    }
}
