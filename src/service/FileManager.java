package service;

import model.RescueIncident;
import model.RescueTeam;
import model.Animal;
import model.Equipment;

import exception.FileOperationException;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class FileManager {

    // Export incidents to CSV
    public void exportIncidents(
            List<RescueIncident> incidents,
            String filePath) throws FileOperationException {

        try (BufferedWriter writer =
                     new BufferedWriter(new FileWriter(filePath))) {

            // CSV heading
            writer.write(
                    "IncidentID,Animals,Condition,Location,"
                            + "AnimalCount,Danger,LocationRisk,"
                            + "PriorityScore,Priority,Status"
            );

            writer.newLine();

            for (RescueIncident incident : incidents) {

                // Get animal names
                List<String> animalNames = new ArrayList<>();

                for (Animal animal : incident.getAnimals()) {
                    animalNames.add(animal.getAnimalType());
                }

                String animals = String.join("|", animalNames);

                String line =
                        incident.getIncidentId() + "," +
                                animals + "," +
                                incident.getCondition() + "," +
                                incident.getLocation() + "," +
                                incident.getAnimalCount() + "," +
                                incident.isImmediateDanger() + "," +
                                incident.getLocationRisk() + "," +
                                incident.getPriorityScore() + "," +
                                incident.getPriority() + "," +
                                incident.getStatus();

                writer.write(line);
                writer.newLine();
            }

            System.out.println("Incident CSV exported successfully.");

        } catch (IOException e) {

            throw new FileOperationException(
                    "Failed to export incidents: "
                            + e.getMessage()
            );
        }
    }

    // Import rescue teams from CSV
    //
    // Format:
    // ID,Name,Members,Categories,Skills,Equipment,MaxIncidents
    //
    // Example:
    // 101,Bird Team,John;David,bird,bird rescue,
    // animal carrier;gloves,2

    public List<RescueTeam> importTeams(String filePath)
            throws FileOperationException {

        List<RescueTeam> teams = new ArrayList<>();

        try (BufferedReader reader =
                     new BufferedReader(new FileReader(filePath))) {

            // Skip heading
            reader.readLine();

            String line;

            while ((line = reader.readLine()) != null) {

                if (line.trim().isEmpty()) {
                    continue;
                }

                String[] data = line.split(",", -1);

                if (data.length != 7) {

                    throw new IOException(
                            "Invalid CSV row: " + line
                    );
                }

                int teamId = Integer.parseInt(data[0].trim());

                String teamName = data[1].trim();

                List<String> members =
                        Arrays.asList(data[2].split(";"));

                List<String> categories =
                        Arrays.asList(data[3].split(";"));

                List<String> skills =
                        Arrays.asList(data[4].split(";"));

                List<String> equipment =
                        Arrays.asList(data[5].split(";"));

                int maxIncidents =
                        Integer.parseInt(data[6].trim());

                RescueTeam team = new RescueTeam(
                        teamId,
                        teamName,
                        members,
                        categories,
                        skills,
                        equipment,
                        maxIncidents
                );

                teams.add(team);
            }

            System.out.println("Teams imported successfully.");

        } catch (IOException | IllegalArgumentException e) {

            throw new FileOperationException(
                    "Failed to import teams: "
                            + e.getMessage()
            );
        }

        return teams;
    }
}