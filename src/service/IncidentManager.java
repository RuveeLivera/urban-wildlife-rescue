package service;

import model.RescueIncident;
import enums.IncidentStatus;
import exception.DuplicateIdException;
import exception.InvalidDataException;

import java.util.ArrayList;
import java.util.List;

public class IncidentManager {

    private List<RescueIncident> incidents;

    // Constructor
    public IncidentManager() {
        incidents = new ArrayList<>();
    }

    // Add incident
    public void addIncident(RescueIncident incident)
            throws DuplicateIdException, InvalidDataException {

        if (incident == null) {
            throw new InvalidDataException(
                    "Incident cannot be null."
            );
        }

        // Check whether ID already exists
        for (RescueIncident existing : incidents) {

            if (existing.getIncidentId().equalsIgnoreCase(
                    incident.getIncidentId())) {

                throw new DuplicateIdException(
                        "Incident ID already exists."
                );
            }
        }

        incidents.add(incident);

        System.out.println("Incident added successfully.");
    }

    // Return all incidents
    public List<RescueIncident> getAllIncidents() {
        return new ArrayList<>(incidents);
    }

    // Search incident by ID
    public RescueIncident findIncidentById(String incidentId) {

        for (RescueIncident incident : incidents) {

            if (incident.getIncidentId().equalsIgnoreCase(
                    incidentId)) {

                return incident;
            }
        }

        return null;
    }

    // Update status
    public boolean updateStatus(
            String incidentId,
            IncidentStatus newStatus) {

        RescueIncident incident =
                findIncidentById(incidentId);

        if (incident == null || newStatus == null) {
            return false;
        }

        incident.setStatus(newStatus);

        return true;
    }

    // Return pending incidents
    public List<RescueIncident> getPendingIncidents() {

        List<RescueIncident> pendingIncidents =
                new ArrayList<>();

        for (RescueIncident incident : incidents) {

            if (incident.getStatus()
                    == IncidentStatus.PENDING_ASSIGNMENT) {

                pendingIncidents.add(incident);
            }
        }

        return pendingIncidents;
    }

    // Total number of incidents
    public int getIncidentCount() {
        return incidents.size();
    }
}