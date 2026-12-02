import enums.IncidentStatus;
import enums.TeamStatus;
import exception.RescueException;
import model.Equipment;
import model.RescueIncident;
import model.RescueTeam;
import service.FileManager;
import service.IncidentManager;
import service.RescueCoordinator;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

public class Main {

    private static Scanner input = new Scanner(System.in);
    private static RescueCoordinator coordinator;

    public static void main(String[] args) {

        setupLogging();

        FileManager fileManager = new FileManager(
                "data/incidents.csv",
                "data/teams.csv",
                "data/rescue_report.txt");

        fileManager.setUseDatabase(true);   // MySQL first, CSV as a fallback

        IncidentManager manager = new IncidentManager(fileManager);

        coordinator = new RescueCoordinator("C001", "Rescue Coordinator", manager);

        System.out.println("==============================================");
        System.out.println("  URBAN WILDLIFE RESCUE COORDINATION SYSTEM");
        System.out.println("==============================================");

        // Load the CSV files. If they are wrong, stop: we must not
        // continue with empty data and then overwrite the files.
        try {
            coordinator.loadData();

            System.out.println("Loaded " + coordinator.getIncidents().size()
                    + " incidents and " + coordinator.getTeams().size()
                    + " rescue teams.");

        } catch (RescueException e) {
            System.out.println("ERROR while loading the data files: "
                    + e.getMessage());
            System.out.println("Please correct the file and start again.");
            return;
        }

        boolean running = true;

        while (running) {

            printMenu();

            String choice = ask("Choose an option: ");

            if (choice == null) {
                break;                  // the input has ended
            }

            if (choice.equals("1")) {
                reportIncident();
            }
            else if (choice.equals("2")) {
                viewIncidents();
            }
            else if (choice.equals("3")) {
                registerTeam();
            }
            else if (choice.equals("4")) {
                searchTeams();
            }
            else if (choice.equals("5")) {
                assignTeam();
            }
            else if (choice.equals("6")) {
                updateStatus();
            }
            else if (choice.equals("7")) {
                generateReport();
            }
            else if (choice.equals("8")) {
                processReportsFile();
            }
            else if (choice.equals("9")) {
                searchAllPending();
            }
            else if (choice.equals("10")) {
                viewTeams();
            }
            else if (choice.equals("0")) {
                running = false;
            }
            else {
                System.out.println("Please enter a number from the menu.");
            }
        }

        System.out.println("Goodbye.");
    }

    // =====================================================
    //  MENU ACTIONS
    // =====================================================

    // Use case: Report Incident
    private static void reportIncident() {

        System.out.println("\n--- Report an incident ---");

        boolean again = true;

        while (again) {

            String[] data = new String[7];

            data[0] = ask("Animal type (Bird / Mammal / Reptile): ");
            data[1] = ask("Condition (injured / trapped / displaced / abandoned): ");
            data[2] = ask("Approximate location: ");
            data[3] = ask("Number of animals: ");
            data[4] = ask("Immediate danger? (yes / no): ");
            data[5] = ask("Special requirements, e.g. climbing equipment, animal carrier (optional): ");
            data[6] = ask("Reporter contact details: ");

            try {
                RescueIncident incident = coordinator.reportIncident(data);

                System.out.println("Incident saved. The incident ID is "
                        + incident.getIncidentId());
                System.out.println("Priority: " + incident.getPriority()
                        + " (score " + incident.getPriorityScore() + ")");

                again = false;

            } catch (RescueException e) {
                System.out.println("ERROR: " + e.getMessage());

                String answer = ask("Enter the details again? (yes / no): ");

                if (answer == null || !answer.equalsIgnoreCase("yes")) {
                    again = false;
                }
            }
        }
    }

    // Use case: View Incident
    private static void viewIncidents() {

        System.out.println("\n--- Incidents (most urgent first) ---");

        List<RescueIncident> list = coordinator.getIncidents();

        if (list.isEmpty()) {
            System.out.println("No incidents were found.");
            return;
        }

        for (RescueIncident incident : list) {
            System.out.println(incident);
        }

        String id = ask("\nEnter an incident ID to see the details (or press Enter): ");

        if (id == null || id.isEmpty()) {
            return;
        }

        try {
            coordinator.viewIncident(id).displayIncident();
        } catch (RescueException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    // Use case: Register Rescue Team
    private static void registerTeam() {

        System.out.println("\n--- Register a rescue team ---");

        try {
            String id = ask("Team ID (for example T006): ");
            List<String> members = splitList(ask("Team members (comma separated): "));
            List<String> animals = splitList(ask("Animal categories (Bird, Mammal, Reptile): "));
            List<String> skills = splitList(ask("Rescue skills (for example first aid, bird handling): "));

            List<Equipment> equipment = new ArrayList<>();

            for (String name : splitList(ask("Equipment (comma separated): "))) {
                equipment.add(new Equipment(name, "General"));
            }

            String statusText = ask("Status (AVAILABLE / UNAVAILABLE, Enter = AVAILABLE): ");

            TeamStatus status = TeamStatus.AVAILABLE;

            if (!statusText.isEmpty()) {
                try {
                    status = TeamStatus.valueOf(statusText.toUpperCase());
                } catch (IllegalArgumentException e) {
                    System.out.println("ERROR: invalid status '" + statusText + "'");
                    return;
                }
            }

            int max;

            try {
                max = Integer.parseInt(ask("Maximum simultaneous incidents: "));
            } catch (NumberFormatException e) {
                System.out.println("ERROR: please enter a whole number.");
                return;
            }

            RescueTeam team = new RescueTeam(id, members, animals,
                    skills, equipment, status, max);

            coordinator.registerTeam(team);

            System.out.println("Team " + team.getTeamId()
                    + " was registered and saved.");

        } catch (RescueException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    // Use case: Search Available Team
    private static void searchTeams() {

        System.out.println("\n--- Search available teams ---");

        try {
            RescueIncident incident = coordinator.viewIncident(ask("Incident ID: "));

            List<RescueTeam> teams = coordinator.searchTeams(incident);

            if (teams.isEmpty()) {
                System.out.println("No suitable team is available. "
                        + "The incident is now PENDING_ASSIGNMENT.");
                return;
            }

            System.out.println("Suitable teams (best first):");

            int rank = 1;

            for (RescueTeam team : teams) {
                System.out.println("  " + rank + ". " + team);
                rank++;
            }

            String teamId = ask("Enter a team ID to assign now (or press Enter to skip): ");

            if (teamId != null && !teamId.isEmpty()) {
                assign(incident, teamId);
            }

        } catch (RescueException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    // Use case: Assign Rescue Team
    private static void assignTeam() {

        System.out.println("\n--- Assign a rescue team ---");

        try {
            RescueIncident incident = coordinator.viewIncident(ask("Incident ID: "));

            assign(incident, ask("Team ID: "));

        } catch (RescueException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    private static void assign(RescueIncident incident, String teamId) {

        RescueTeam team = null;

        for (RescueTeam t : coordinator.getTeams()) {

            if (t.getTeamId().equalsIgnoreCase(teamId.trim())) {
                team = t;
            }
        }

        if (team == null) {
            System.out.println("ERROR: team ID not recognised: '" + teamId + "'");
            return;
        }

        try {
            coordinator.assignTeam(incident, team);

            System.out.println("Team " + team.getTeamId() + " was assigned to "
                    + incident.getIncidentId() + " and the assignment was saved.");

        } catch (RescueException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    // Use case: Update Incident Status
    private static void updateStatus() {

        System.out.println("\n--- Update incident status ---");

        try {
            RescueIncident incident = coordinator.viewIncident(ask("Incident ID: "));

            System.out.println("Current status: " + incident.getStatus());
            System.out.println("  1. IN_PROGRESS");
            System.out.println("  2. COMPLETED");

            String choice = ask("New status: ");

            IncidentStatus status;

            if ("1".equals(choice)) {
                status = IncidentStatus.IN_PROGRESS;
            }
            else if ("2".equals(choice)) {
                status = IncidentStatus.COMPLETED;
            }
            else {
                System.out.println("ERROR: please choose 1 or 2.");
                return;
            }

            coordinator.updateStatus(incident, status);

            System.out.println("Status updated to " + status + ".");

        } catch (RescueException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    // Use case: Generate Rescue Report
    private static void generateReport() {

        System.out.println("\n--- Rescue report ---");

        try {
            System.out.println(coordinator.generateReport());
            System.out.println("The report was saved to data/rescue_report.txt");

        } catch (RescueException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    // Concurrency: many reports at the same time (one thread for each report)
    private static void processReportsFile() {

        System.out.println("\n--- Process incoming reports (threads) ---");

        String fileName = ask("Reports file (Enter = data/incoming_reports.csv): ");

        if (fileName == null || fileName.isEmpty()) {
            fileName = "data/incoming_reports.csv";
        }

        try {
            coordinator.processReportsFile(fileName);
        } catch (RescueException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    // Concurrency: search teams for all pending incidents (one thread each)
    private static void searchAllPending() {

        System.out.println("\n--- Search teams for all pending incidents (threads) ---");

        try {
            coordinator.searchAllPending();
        } catch (RescueException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    private static void viewTeams() {

        System.out.println("\n--- Rescue teams ---");

        for (RescueTeam team : coordinator.getTeams()) {
            team.displayTeam();
        }
    }

    // =====================================================
    //  SMALL HELPERS
    // =====================================================

    private static void printMenu() {

        System.out.println("\n---------------- MENU ----------------");
        System.out.println(" 1. Report a new incident");
        System.out.println(" 2. View incidents");
        System.out.println(" 3. Register a rescue team");
        System.out.println(" 4. Search available teams for an incident");
        System.out.println(" 5. Assign a rescue team");
        System.out.println(" 6. Update incident status");
        System.out.println(" 7. Generate rescue report");
        System.out.println(" 8. Process incoming reports file (threads)");
        System.out.println(" 9. Search teams for all pending incidents (threads)");
        System.out.println("10. View rescue teams");
        System.out.println(" 0. Exit");
    }

    // Reads one line. Returns null if the input has ended.
    private static String ask(String question) {

        System.out.print(question);

        if (!input.hasNextLine()) {
            return null;
        }

        return input.nextLine().trim();
    }

    // "a, b, c"  ->  [a, b, c]
    private static List<String> splitList(String text) {

        List<String> list = new ArrayList<>();

        if (text != null) {

            for (String part : text.split("[,;]")) {

                if (!part.trim().isEmpty()) {
                    list.add(part.trim());
                }
            }
        }

        return list;
    }

    // Writes the log messages to logs/rescue.log
    private static void setupLogging() {

        try {
            System.setProperty("java.util.logging.SimpleFormatter.format",
                    "%1$tF %1$tT %4$-7s %3$s - %5$s%n");

            new File("logs").mkdirs();

            Logger root = Logger.getLogger("");

            for (Handler handler : root.getHandlers()) {
                root.removeHandler(handler);
            }

            FileHandler fileHandler = new FileHandler("logs/rescue.log", true);
            fileHandler.setFormatter(new SimpleFormatter());

            root.addHandler(fileHandler);
            root.setLevel(Level.INFO);

        } catch (IOException e) {
            System.out.println("Logging to a file is not available: " + e.getMessage());
        }
    }
}