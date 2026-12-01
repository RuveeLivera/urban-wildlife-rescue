package model;

import enums.TeamStatus;
import exception.InvalidDataException;
import exception.TeamAssignmentException;

import java.util.ArrayList;
import java.util.List;

/*
 * Status rule:
 *   AVAILABLE   = the team has free space (currentWorkload < maxIncidents)
 *   ASSIGNED    = the team is full
 *   UNAVAILABLE = the team is off duty
 */
public class RescueTeam {

    private String teamId;

    private List<String> members;
    private List<String> animalCategories;
    private List<String> rescueSkills;
    private List<Equipment> equipment;

    private TeamStatus status;

    private int maxIncidents;
    private int currentWorkload;

    // Constructor: a wrong team is rejected with InvalidDataException
    public RescueTeam(String teamId,
                      List<String> members,
                      List<String> animalCategories,
                      List<String> rescueSkills,
                      List<Equipment> equipment,
                      TeamStatus status,
                      int maxIncidents) throws InvalidDataException {

        if (teamId == null || teamId.trim().isEmpty()) {
            throw new InvalidDataException(
                    "Team ID cannot be empty."
            );
        }

        if (members == null || members.isEmpty()) {
            throw new InvalidDataException(
                    "Team " + teamId + ": at least one member is required."
            );
        }

        if (animalCategories == null || animalCategories.isEmpty()) {
            throw new InvalidDataException(
                    "Team " + teamId + ": at least one animal category is required."
            );
        }

        if (rescueSkills == null || rescueSkills.isEmpty()) {
            throw new InvalidDataException(
                    "Team " + teamId + ": at least one rescue skill is required."
            );
        }

        if (status == null) {
            throw new InvalidDataException(
                    "Team " + teamId + ": status is required."
            );
        }

        if (maxIncidents <= 0) {
            throw new InvalidDataException(
                    "Team " + teamId + ": maximum incidents must be greater than zero."
            );
        }

        this.teamId = teamId.trim();

        this.members = new ArrayList<>(members);

        // Each category must be Bird, Mammal or Reptile
        this.animalCategories = new ArrayList<>();
        for (String category : animalCategories) {
            this.animalCategories.add(Animal.checkType(category));
        }

        this.rescueSkills = new ArrayList<>(rescueSkills);

        this.equipment =
                equipment == null
                        ? new ArrayList<>()
                        : new ArrayList<>(equipment);

        this.status = status;
        this.maxIncidents = maxIncidents;
        this.currentWorkload = 0;

        updateStatus();
    }

    // ---------- Methods from the class diagram ----------

    // A team can take a new incident only when it is AVAILABLE and not full
    public boolean isAvailable() {

        return status == TeamStatus.AVAILABLE
                && currentWorkload < maxIncidents;
    }

    // Can this team work with this kind of animal?
    public boolean canHandle(Animal animal) {

        for (String category : animalCategories) {

            if (category.equalsIgnoreCase(animal.getAnimalType())) {
                return true;
            }
        }

        return false;
    }

    // Does the team have ALL the required skills?
    public boolean hasSkills(List<String> required) {

        for (String skill : required) {

            boolean found = false;

            for (String teamSkill : rescueSkills) {

                if (teamSkill.equalsIgnoreCase(skill.trim())) {
                    found = true;
                    break;
                }
            }

            if (!found) {
                return false;
            }
        }

        return true;
    }

    // Does the team have ALL the required equipment?
    public boolean hasEquipment(List<Equipment> required) {

        return getMissingEquipment(required).isEmpty();
    }

    // The team takes one more incident
    public void takeIncident() throws TeamAssignmentException {

        if (!isAvailable()) {
            throw new TeamAssignmentException(
                    "Team " + teamId + " is not available (status "
                            + status + ", workload " + currentWorkload
                            + "/" + maxIncidents + ")"
            );
        }

        currentWorkload++;
        updateStatus();
    }

    // The team finishes one incident
    public void releaseIncident() {

        if (currentWorkload > 0) {
            currentWorkload--;
        }

        updateStatus();
    }

    // ---------- Helpers ----------

    // Equipment that the incident needs but this team does not have
    public List<Equipment> getMissingEquipment(List<Equipment> required) {

        List<Equipment> missing = new ArrayList<>();

        for (Equipment needed : required) {

            boolean found = false;

            for (Equipment own : equipment) {

                if (own.hasSameName(needed)) {
                    found = true;
                    break;
                }
            }

            if (!found) {
                missing.add(needed);
            }
        }

        return missing;
    }

    // Keeps the status correct: full team = ASSIGNED, team with space = AVAILABLE
    private void updateStatus() {

        if (status == TeamStatus.UNAVAILABLE) {
            return;                 // an off-duty team stays off duty
        }

        if (currentWorkload >= maxIncidents) {
            status = TeamStatus.ASSIGNED;
        }
        else {
            status = TeamStatus.AVAILABLE;
        }
    }

    // ---------- Getters ----------

    public String getTeamId() {
        return teamId;
    }

    public List<String> getMembers() {
        return new ArrayList<>(members);
    }

    public List<String> getAnimalCategories() {
        return new ArrayList<>(animalCategories);
    }

    public List<String> getRescueSkills() {
        return new ArrayList<>(rescueSkills);
    }

    public List<Equipment> getEquipment() {
        return new ArrayList<>(equipment);
    }

    public TeamStatus getStatus() {
        return status;
    }

    public int getMaxIncidents() {
        return maxIncidents;
    }

    public int getCurrentWorkload() {
        return currentWorkload;
    }

    // Display team information
    public void displayTeam() {

        System.out.println("\n----------------------------------");
        System.out.println("RESCUE TEAM DETAILS");
        System.out.println("----------------------------------");

        System.out.println("Team ID: " + teamId);
        System.out.println("Members: " + members);
        System.out.println("Animal Categories: " + animalCategories);
        System.out.println("Rescue Skills: " + rescueSkills);
        System.out.println("Equipment: " + equipment);
        System.out.println("Status: " + status);
        System.out.println("Current Workload: " + currentWorkload
                + " / " + maxIncidents);

        System.out.println("----------------------------------");
    }

    @Override
    public String toString() {

        return teamId + " | " + animalCategories + " | " + status
                + " | workload " + currentWorkload + "/" + maxIncidents;
    }
}
