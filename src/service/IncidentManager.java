package service;

import enums.IncidentStatus;
import enums.LocationRisk;
import exception.DuplicateIdException;
import exception.InvalidDataException;
import exception.RescueException;
import exception.TeamAssignmentException;
import model.Animal;
import model.Equipment;
import model.RescueIncident;
import model.RescueTeam;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public class IncidentManager {

    private static final Logger LOG =
            Logger.getLogger(IncidentManager.class.getName());

    private List<RescueIncident> incidents = new ArrayList<>();
    private List<RescueTeam> teams = new ArrayList<>();
    private int idCounter = 0;

    private PriorityCalculator calculator = new PriorityCalculator();
    private TeamMatcher matcher = new TeamMatcher(teams);
    private FileManager fileManager;

    // Constructor
    public IncidentManager(FileManager fileManager) {
        this.fileManager = fileManager;
    }

    // =====================================================
    //  LOADING AND GETTING DATA
    // =====================================================

    // Load incidents and teams from the CSV files
    public void loadData() throws RescueException {

        List<RescueTeam> loadedTeams = fileManager.loadTeams();
        List<RescueIncident> loadedIncidents = fileManager.loadIncidents();

        // The workload of a team is rebuilt from the incidents:
        // every ASSIGNED or IN_PROGRESS incident uses one place of its team
        for (RescueIncident incident : loadedIncidents) {

            if (incident.getStatus() == IncidentStatus.ASSIGNED
                    || incident.getStatus() == IncidentStatus.IN_PROGRESS) {

                RescueTeam team = findTeamById(loadedTeams,
                        incident.getAssignedTeamId());

                if (team == null) {
                    throw new InvalidDataException(
                            "Incident " + incident.getIncidentId()
                                    + " is assigned to an unknown team: "
                                    + incident.getAssignedTeamId()
                    );
                }

                try {
                    team.takeIncident();
                } catch (TeamAssignmentException e) {
                    throw new InvalidDataException(
                            "Data error: " + e.getMessage()
                    );
                }
            }
        }

        teams.clear();
        teams.addAll(loadedTeams);

        incidents.clear();
        incidents.addAll(loadedIncidents);

        // idCounter = the biggest number used in the IDs (INC-0007 -> 7)
        idCounter = 0;

        for (RescueIncident incident : incidents) {

            String id = incident.getIncidentId();

            if (id.toUpperCase().startsWith("INC-")) {

                try {
                    int number = Integer.parseInt(id.substring(4));

                    if (number > idCounter) {
                        idCounter = number;
                    }
                } catch (NumberFormatException e) {
                    // an ID in another format: ignore it
                }
            }
        }

        LOG.info("Loaded " + incidents.size() + " incidents and "
                + teams.size() + " teams");
    }

    // All incidents, most urgent first
    public List<RescueIncident> getIncidents() {
        return sortByPriority(incidents);
    }

    public List<RescueTeam> getTeams() {
        return new ArrayList<>(teams);
    }

    // Read a file of raw reports (used by the concurrent processing)
    public List<String[]> loadReports(String fileName)
            throws RescueException {

        return fileManager.loadReports(fileName);
    }

    // =====================================================
    //  REPORT INCIDENT
    // =====================================================

    // From the class diagram: one animal, a location, danger and contact
    public synchronized RescueIncident reportIncident(
            Animal animal,
            String location,
            boolean danger,
            String contact) throws RescueException {

        RescueIncident incident = buildIncident(animal, 1, location,
                danger, new ArrayList<Equipment>(), contact);

        return finishReport(incident);
    }

    // The full report as text:
    // {animal type, condition, location, number of animals,
    //  immediate danger (yes/no), special requirements, contact}
    public synchronized RescueIncident reportIncident(String[] data)
            throws RescueException {

        RescueIncident incident = createIncident(data);

        return finishReport(incident);
    }

    // Checks the report and creates the incident (it is not saved yet).
    // Not synchronized as a whole: many threads may run it at the same time.
    RescueIncident createIncident(String[] data)
            throws InvalidDataException {

        if (data == null || data.length < 7) {
            throw new InvalidDataException(
                    "A report needs 7 fields but "
                            + (data == null ? 0 : data.length)
                            + " were given."
            );
        }

        // Invalid animal type or condition throws an exception here
        Animal template = Animal.create(data[0], "TEMP", data[1]);

        int count = parseCount(data[3]);
        boolean danger = parseYesNo(data[4]);
        List<Equipment> equipment = splitEquipment(data[5]);

        return buildIncident(template, count, data[2], danger,
                equipment, data[6]);
    }

    // Creates the incident object with its own unique ID
    private RescueIncident buildIncident(
            Animal template,
            int count,
            String location,
            boolean danger,
            List<Equipment> equipment,
            String contact) throws InvalidDataException {

        // ----- validate -----
        if (template == null) {
            throw new InvalidDataException("An animal is required.");
        }

        if (location == null || location.trim().isEmpty()) {
            throw new InvalidDataException("Location is required.");
        }

        if (count < 1) {
            throw new InvalidDataException(
                    "Number of animals must be at least 1."
            );
        }

        if (contact == null || contact.trim().isEmpty()) {
            throw new InvalidDataException(
                    "Reporter contact details are required."
            );
        }

        // ----- create -----
        String id = generateUniqueId();

        List<Animal> animals = new ArrayList<>();

        for (int n = 1; n <= count; n++) {
            animals.add(Animal.create(template.getAnimalType(),
                    id + "-A" + n, template.getCondition()));
        }

        return new RescueIncident(
                id,
                animals,
                location,
                detectLocationRisk(location),
                danger,
                deriveSkills(template),
                equipment,
                contact);
    }

    // Gives the next free incident ID. "synchronized" = one thread at a time,
    // so two threads can never get the same ID.
    private synchronized String generateUniqueId() {

        String id;

        do {
            idCounter++;
            id = String.format("INC-%04d", idCounter);
        } while (idExists(id));

        return id;
    }

    private boolean idExists(String id) {

        for (RescueIncident incident : incidents) {

            if (incident.getIncidentId().equalsIgnoreCase(id)) {
                return true;
            }
        }

        return false;
    }

    // Assess the priority, check the ID, save to the file, add to the list
    private RescueIncident finishReport(RescueIncident incident)
            throws RescueException {

        assessPriority(incident);
        addAndSave(incident);

        LOG.info("Reported " + incident.getIncidentId()
                + " priority " + incident.getPriority());

        return incident;
    }

    // If the file cannot be saved, the incident is NOT added to the list
    private synchronized void addAndSave(RescueIncident incident)
            throws RescueException {

        if (idExists(incident.getIncidentId())) {
            throw new DuplicateIdException(
                    "Incident ID " + incident.getIncidentId()
                            + " already exists."
            );
        }

        fileManager.saveIncident(incident);
        incidents.add(incident);
    }

    /*
     * CONCURRENCY: processes many incoming reports.
     * 1. one thread per report checks it and creates the incident (ReportTask)
     * 2. one thread per incident calculates the priority (calculateAll)
     * 3. the valid incidents are saved
     */
    public void reportIncidentsConcurrently(List<String[]> list) {

        List<ReportTask> tasks = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();

        // 1. start one thread for each report
        int number = 1;

        for (String[] data : list) {

            ReportTask task = new ReportTask(data, number, this);
            Thread thread = new Thread(task, "ReportThread-" + number);

            tasks.add(task);
            threads.add(thread);

            thread.start();
            number++;
        }

        // wait for all threads
        for (Thread thread : threads) {

            try {
                thread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        // collect the incidents that were valid
        List<RescueIncident> created = new ArrayList<>();

        for (ReportTask task : tasks) {

            if (task.getIncident() != null) {
                created.add(task.getIncident());
            }
        }

        // 2. calculate the priorities at the same time
        try {
            calculator.calculateAll(created);
        } catch (InvalidDataException e) {
            System.out.println("Priority problem: " + e.getMessage());
        }

        // 3. save the valid incidents one by one
        int saved = 0;

        for (ReportTask task : tasks) {

            if (task.getIncident() != null) {

                try {
                    addAndSave(task.getIncident());
                    saved++;
                } catch (RescueException e) {
                    System.out.println("Report " + task.getNumber()
                            + " could not be saved: " + e.getMessage());
                }
            }
        }

        System.out.println("Reports received: " + list.size()
                + ", saved: " + saved
                + ", rejected or failed: " + (list.size() - saved));
    }

    // =====================================================
    //  PRIORITY
    // =====================================================

    public void assessPriority(RescueIncident incident)
            throws InvalidDataException {

        int score = calculator.calculateScore(incident);

        incident.setPriority(score, calculator.categorise(score));
    }

    // =====================================================
    //  VIEW
    // =====================================================

    public RescueIncident viewIncident(String incidentId)
            throws InvalidDataException {

        if (incidentId != null) {

            for (RescueIncident incident : incidents) {

                if (incident.getIncidentId().equalsIgnoreCase(
                        incidentId.trim())) {

                    return incident;
                }
            }
        }

        throw new InvalidDataException(
                "Incident ID not recognised: '" + incidentId + "'"
        );
    }

    // =====================================================
    //  SEARCH TEAMS
    // =====================================================

    // Finds suitable teams. If there is none, the incident becomes PENDING_ASSIGNMENT.
    public List<RescueTeam> searchTeams(RescueIncident incident)
            throws RescueException {

        if (incident == null) {
            throw new InvalidDataException("No incident was given.");
        }

        if (!incident.isPending()) {
            throw new InvalidDataException(
                    "Incident " + incident.getIncidentId()
                            + " is not waiting for a team (status "
                            + incident.getStatus() + ")."
            );
        }

        List<RescueTeam> found = matcher.findTeams(incident);

        if (found.isEmpty()) {
            setPending(incident);
        }

        return found;
    }

    // CONCURRENCY: searches teams for ALL pending incidents at the same time
    public synchronized void searchAllPending() throws RescueException {

        List<RescueIncident> pending = new ArrayList<>();

        for (RescueIncident incident : incidents) {

            if (incident.isPending()) {
                pending.add(incident);
            }
        }

        if (pending.isEmpty()) {
            System.out.println("There are no pending incidents.");
            return;
        }

        matcher.searchAll(sortByPriority(pending));

        // some incidents may have become PENDING_ASSIGNMENT
        fileManager.saveAllIncidents(incidents);
    }

    private synchronized void setPending(RescueIncident incident)
            throws RescueException {

        IncidentStatus oldStatus = incident.getStatus();

        if (oldStatus == IncidentStatus.PENDING_ASSIGNMENT) {
            return;
        }

        incident.setStatus(IncidentStatus.PENDING_ASSIGNMENT);

        try {
            fileManager.saveAllIncidents(incidents);
        } catch (RescueException e) {
            incident.setStatus(oldStatus);          // undo
            throw e;
        }
    }

    // =====================================================
    //  ASSIGN TEAM
    // =====================================================

    public synchronized void assignTeam(RescueIncident incident,
                                        RescueTeam team)
            throws RescueException {

        if (incident == null || team == null) {
            throw new InvalidDataException(
                    "An incident and a team are required."
            );
        }

        // ----- checks -----
        if (!incident.isPending()) {
            throw new TeamAssignmentException(
                    "Incident " + incident.getIncidentId()
                            + " cannot be assigned because its status is "
                            + incident.getStatus() + "."
            );
        }

        if (!team.isAvailable()) {
            throw new TeamAssignmentException(
                    "Team " + team.getTeamId() + " is not available (status "
                            + team.getStatus() + ", workload "
                            + team.getCurrentWorkload() + "/"
                            + team.getMaxIncidents() + ")."
            );
        }

        if (!team.canHandle(incident.getFirstAnimal())) {
            throw new TeamAssignmentException(
                    "Team " + team.getTeamId() + " does not handle "
                            + incident.getFirstAnimal().getAnimalType()
                            + " incidents."
            );
        }

        if (!team.hasEquipment(incident.getRequiredEquipment())) {
            throw new TeamAssignmentException(
                    "Team " + team.getTeamId()
                            + " does not have the required equipment: "
                            + team.getMissingEquipment(
                            incident.getRequiredEquipment())
            );
        }

        // ----- assign -----
        IncidentStatus oldStatus = incident.getStatus();

        team.takeIncident();
        incident.assignTeam(team.getTeamId());
        incident.setStatus(IncidentStatus.ASSIGNED);

        try {
            fileManager.saveAllIncidents(incidents);
        } catch (RescueException e) {
            // the file could not be saved: undo everything
            incident.assignTeam(null);
            incident.setStatus(oldStatus);
            team.releaseIncident();
            throw e;
        }

        LOG.info("Assigned team " + team.getTeamId()
                + " to " + incident.getIncidentId());
    }

    // =====================================================
    //  UPDATE STATUS
    // =====================================================

    // Allowed changes: ASSIGNED -> IN_PROGRESS, ASSIGNED -> COMPLETED,
    //                  IN_PROGRESS -> COMPLETED
    public synchronized void updateStatus(RescueIncident incident,
                                          IncidentStatus newStatus)
            throws RescueException {

        if (incident == null || newStatus == null) {
            throw new InvalidDataException(
                    "An incident and a status are required."
            );
        }

        IncidentStatus oldStatus = incident.getStatus();

        boolean allowed = false;

        if (oldStatus == IncidentStatus.ASSIGNED
                && (newStatus == IncidentStatus.IN_PROGRESS
                || newStatus == IncidentStatus.COMPLETED)) {
            allowed = true;
        }

        if (oldStatus == IncidentStatus.IN_PROGRESS
                && newStatus == IncidentStatus.COMPLETED) {
            allowed = true;
        }

        if (!allowed) {
            throw new InvalidDataException(
                    "Status change from " + oldStatus + " to "
                            + newStatus + " is not allowed."
            );
        }

        // When the incident is completed, its team is released
        RescueTeam team = null;

        if (newStatus == IncidentStatus.COMPLETED) {

            team = findTeamById(teams, incident.getAssignedTeamId());

            if (team == null) {
                throw new InvalidDataException(
                        "The team of " + incident.getIncidentId()
                                + " was not found."
                );
            }

            team.releaseIncident();
        }

        incident.setStatus(newStatus);

        try {
            fileManager.saveAllIncidents(incidents);
        } catch (RescueException e) {
            // the file could not be saved: undo everything
            incident.setStatus(oldStatus);

            if (team != null) {
                team.takeIncident();
            }

            throw e;
        }

        LOG.info("Status of " + incident.getIncidentId()
                + " changed from " + oldStatus + " to " + newStatus);
    }

    // =====================================================
    //  REGISTER TEAM
    // =====================================================

    public synchronized void registerTeam(RescueTeam team)
            throws RescueException {

        if (team == null) {
            throw new InvalidDataException("Team information is missing.");
        }

        // Duplicate team ID?
        if (findTeamById(teams, team.getTeamId()) != null) {
            throw new DuplicateIdException(
                    "Team ID " + team.getTeamId() + " is already in use."
            );
        }

        fileManager.saveTeam(team);
        teams.add(team);

        LOG.info("Registered team " + team.getTeamId());
    }

    // =====================================================
    //  REPORT
    // =====================================================

    // Creates the report of completed and pending incidents, saves it, returns it
    public String generateReport() throws RescueException {

        if (incidents.isEmpty()) {
            throw new InvalidDataException(
                    "No incidents are available for a report."
            );
        }

        List<RescueIncident> completed = new ArrayList<>();
        List<RescueIncident> pending = new ArrayList<>();

        for (RescueIncident incident : sortByPriority(incidents)) {

            if (incident.isCompleted()) {
                completed.add(incident);
            }
            else {
                pending.add(incident);
            }
        }

        StringBuilder report = new StringBuilder();

        report.append("URBAN WILDLIFE RESCUE COORDINATION SYSTEM - REPORT\n");
        report.append("Total incidents: " + incidents.size()
                + "   Completed: " + completed.size()
                + "   Pending: " + pending.size() + "\n\n");

        report.append("COMPLETED INCIDENTS (" + completed.size() + ")\n");
        report.append("---------------------------------------------\n");

        if (completed.isEmpty()) {
            report.append("(none)\n");
        }

        for (RescueIncident incident : completed) {
            report.append(incident + " | team " + incident.getAssignedTeamId() + "\n");
        }

        report.append("\nPENDING INCIDENTS (" + pending.size()
                + ") - most urgent first\n");
        report.append("---------------------------------------------\n");

        if (pending.isEmpty()) {
            report.append("(none)\n");
        }

        for (RescueIncident incident : pending) {
            report.append(incident + "\n");
        }

        fileManager.writeReport(report.toString());

        return report.toString();
    }

    // =====================================================
    //  SMALL HELPERS
    // =====================================================

    private RescueTeam findTeamById(List<RescueTeam> list, String teamId) {

        if (teamId != null) {

            for (RescueTeam team : list) {

                if (team.getTeamId().equalsIgnoreCase(teamId.trim())) {
                    return team;
                }
            }
        }

        return null;
    }

    // Simple sort: the most urgent incident goes first
    // (CRITICAL before HIGH ..., then the higher score first)
    private List<RescueIncident> sortByPriority(List<RescueIncident> list) {

        List<RescueIncident> sorted = new ArrayList<>(list);

        for (int i = 0; i < sorted.size() - 1; i++) {

            int best = i;

            for (int j = i + 1; j < sorted.size(); j++) {

                RescueIncident a = sorted.get(j);
                RescueIncident b = sorted.get(best);

                if (a.getPriority().ordinal() < b.getPriority().ordinal()
                        || (a.getPriority() == b.getPriority()
                        && a.getPriorityScore() > b.getPriorityScore())) {

                    best = j;
                }
            }

            RescueIncident temp = sorted.get(i);
            sorted.set(i, sorted.get(best));
            sorted.set(best, temp);
        }

        return sorted;
    }

    // Location risk from the words in the location text
    private LocationRisk detectLocationRisk(String location) {

        String text = location.toLowerCase();

        String[] highWords = {"road", "highway", "railway", "junction",
                "bridge", "canal", "river", "lake", "culvert", "drain",
                "construction", "roof", "mawatha", "expressway", "toll"};

        String[] lowWords = {"park", "garden", "temple", "school",
                "playground", "sanctuary", "forest", "wetland"};

        for (String word : highWords) {

            if (text.contains(word)) {
                return LocationRisk.HIGH;
            }
        }

        for (String word : lowWords) {

            if (text.contains(word)) {
                return LocationRisk.LOW;
            }
        }

        return LocationRisk.MEDIUM;
    }

    // Skills a team needs: one for the animal type and one for the condition
    private List<String> deriveSkills(Animal animal) {

        List<String> skills = new ArrayList<>();

        skills.add(animal.getAnimalType().toLowerCase() + " handling");

        switch (animal.getCondition()) {
            case INJURED:
                skills.add("first aid");
                break;
            case TRAPPED:
                skills.add("trapped rescue");
                break;
            case DISPLACED:
                skills.add("relocation");
                break;
            default:                    // ABANDONED
                skills.add("hand rearing");
                break;
        }

        return skills;
    }

    private int parseCount(String text) throws InvalidDataException {

        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new InvalidDataException(
                    "Number of animals must be a whole number, not '"
                            + text + "'."
            );
        }
    }

    private boolean parseYesNo(String text) throws InvalidDataException {

        String t = text.trim();

        if (t.equalsIgnoreCase("yes") || t.equalsIgnoreCase("y")) {
            return true;
        }

        if (t.equalsIgnoreCase("no") || t.equalsIgnoreCase("n")) {
            return false;
        }

        throw new InvalidDataException(
                "Immediate danger must be yes or no, not '" + text + "'."
        );
    }

    // "climbing equipment, animal carrier"  ->  two Equipment objects
    private List<Equipment> splitEquipment(String text)
            throws InvalidDataException {

        List<Equipment> list = new ArrayList<>();

        if (text != null) {

            for (String part : text.split("[,;]")) {

                if (!part.trim().isEmpty()) {
                    list.add(new Equipment(part.trim(), "General"));
                }
            }
        }

        return list;
    }
}
