package service;

import model.RescueIncident;
import model.RescueTeam;
import model.Animal;
import model.Equipment;

import java.util.ArrayList;
import java.util.List;

public class TeamMatcher {

    // Find suitable teams for an incident
    public List<RescueTeam> findSuitableTeams(
            RescueIncident incident,
            List<RescueTeam> teams) {

        List<RescueTeam> suitableTeams =
                new ArrayList<>();

        if (incident == null || teams == null) {
            return suitableTeams;
        }

        for (RescueTeam team : teams) {

            // Check availability
            if (!team.isAvailable()) {
                continue;
            }

            // Check animal category
            boolean animalCompatible = true;

            for (Animal animal : incident.getAnimals()) {

                if (!team.canHandleAnimal(
                        animal.getAnimalCategory())) {

                    animalCompatible = false;
                    break;
                }
            }

            if (!animalCompatible) {
                continue;
            }

            // Check required skills
            if (!team.hasRequiredSkills(
                    incident.getRequiredSkills())) {

                continue;
            }

            // Convert Equipment objects to names
            List<String> requiredEquipmentNames =
                    new ArrayList<>();

            for (Equipment equipment :
                    incident.getRequiredEquipments()) {

                requiredEquipmentNames.add(
                        equipment.getName()
                );
            }

            // Check equipment compatibility
            if (!team.hasRequiredEquipment(
                    requiredEquipmentNames)) {

                continue;
            }

            // Team passed all checks
            suitableTeams.add(team);
        }

        return suitableTeams;
    }
}