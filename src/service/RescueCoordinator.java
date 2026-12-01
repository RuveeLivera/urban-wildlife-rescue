package service;

import enums.IncidentStatus;
import exception.RescueException;
import model.Animal;
import model.RescueIncident;
import model.RescueTeam;

import java.util.List;

/*
 * The coordinator is the entry point of the system.
 * Main talks only to this class, and this class passes every job
 * to the IncidentManager.
 */
public class RescueCoordinator {

    private String coordinatorId;
    private String name;
    private IncidentManager manager;

    // Constructor
    public RescueCoordinator(String coordinatorId,
                             String name,
                             IncidentManager manager) {

        this.coordinatorId = coordinatorId;
        this.name = name;
        this.manager = manager;
    }

    public String getCoordinatorId() {
        return coordinatorId;
    }

    public String getName() {
        return name;
    }

    // ---------- Methods from the class diagram ----------

    public RescueIncident reportIncident(Animal animal, String location,
                                         boolean danger, String contact)
            throws RescueException {

        return manager.reportIncident(animal, location, danger, contact);
    }

    public RescueIncident viewIncident(String incidentId)
            throws RescueException {

        return manager.viewIncident(incidentId);
    }

    public List<RescueTeam> searchTeams(RescueIncident incident)
            throws RescueException {

        return manager.searchTeams(incident);
    }

    public void registerTeam(RescueTeam team) throws RescueException {
        manager.registerTeam(team);
    }

    public void assignTeam(RescueIncident incident, RescueTeam team)
            throws RescueException {

        manager.assignTeam(incident, team);
    }

    public void updateStatus(RescueIncident incident, IncidentStatus status)
            throws RescueException {

        manager.updateStatus(incident, status);
    }

    public String generateReport() throws RescueException {
        return manager.generateReport();
    }

    // ---------- Extra methods needed by the menu ----------

    public void loadData() throws RescueException {
        manager.loadData();
    }

    // The full report typed by the user (7 fields as text)
    public RescueIncident reportIncident(String[] data)
            throws RescueException {

        return manager.reportIncident(data);
    }

    // Reads a file of reports and processes them with threads
    public void processReportsFile(String fileName)
            throws RescueException {

        manager.reportIncidentsConcurrently(manager.loadReports(fileName));
    }

    // Searches teams for all pending incidents with threads
    public void searchAllPending() throws RescueException {
        manager.searchAllPending();
    }

    public List<RescueIncident> getIncidents() {
        return manager.getIncidents();
    }

    public List<RescueTeam> getTeams() {
        return manager.getTeams();
    }
}
