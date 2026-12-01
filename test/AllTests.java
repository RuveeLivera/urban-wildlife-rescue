import enums.*;
import exception.*;
import model.*;
import service.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/*
 * Simple test program (no JUnit needed).
 * Run it from the project folder:   java -cp out AllTests
 * Every test uses a temporary copy of the data folder, so your real data is never changed.
 */
public class AllTests {

    interface Action { void run() throws Exception; }

    static int passed = 0;
    static int failed = 0;

    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("  PASS  " + name); }
        else    { failed++; System.out.println("  FAIL  " + name); }
    }

    static void expectThrows(String name, Class<?> type, Action action) {
        try {
            action.run();
            check(name + " (no exception)", false);
        } catch (Exception e) {
            check(name + " -> " + e.getClass().getSimpleName(), type.isInstance(e));
        }
    }

    // ---------- helpers ----------

    static Path tempDir() throws IOException {
        Path dir = Files.createTempDirectory("rescue-test");
        Files.copy(Paths.get("data/incidents.csv"), dir.resolve("incidents.csv"));
        Files.copy(Paths.get("data/teams.csv"), dir.resolve("teams.csv"));
        return dir;
    }

    static FileManager files(Path dir) {
        return new FileManager(dir.resolve("incidents.csv").toString(),
                dir.resolve("teams.csv").toString(), dir.resolve("report.txt").toString());
    }

    static IncidentManager manager(Path dir) throws Exception {
        IncidentManager m = new IncidentManager(files(dir));
        m.loadData();
        return m;
    }

    static String[] report(String type, String cond, String loc, String count, String danger, String needs) {
        return new String[]{type, cond, loc, count, danger, needs, "0771112222"};
    }

    static RescueIncident incident(String cond, int count, boolean danger, LocationRisk risk, String type) throws Exception {
        List<Animal> animals = new ArrayList<>();
        for (int i = 0; i < count; i++) animals.add(Animal.create(type, "A" + i, cond));
        return new RescueIncident("INC-T", animals, "Somewhere", risk, danger,
                new ArrayList<String>(), new ArrayList<Equipment>(), "0770000000");
    }

    static RescueTeam teamOf(RescueTeam... all) { return all[0]; }

    static RescueTeam findTeam(IncidentManager m, String id) {
        for (RescueTeam t : m.getTeams()) if (t.getTeamId().equals(id)) return t;
        return null;
    }

    static void quiet(Action a) throws Exception {          // hides the thread messages
        PrintStream old = System.out;
        System.setOut(new PrintStream(new OutputStream() { public void write(int b) { } }));
        try { a.run(); } finally { System.setOut(old); }
    }

    // ---------- tests ----------

    public static void main(String[] args) throws Exception {
        java.util.logging.Logger.getLogger("").setLevel(java.util.logging.Level.OFF);
        priorityTests();
        exceptionTests();
        workflowTests();
        fileTests();
        concurrencyTests();
        System.out.println("\nResult: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    static void priorityTests() throws Exception {
        System.out.println("\n[Priority]");
        PriorityCalculator calc = new PriorityCalculator();
        check("Injured bird, danger, high risk = 87",
                calc.calculateScore(incident("injured", 1, true, LocationRisk.HIGH, "Bird")) == 87);
        check("Displaced bird, no danger, low risk = 17",
                calc.calculateScore(incident("displaced", 1, false, LocationRisk.LOW, "Bird")) == 17);
        check("Score is never more than 100",
                calc.calculateScore(incident("injured", 5, true, LocationRisk.HIGH, "Mammal")) == 100);
        check("75 is CRITICAL", calc.categorise(75) == PriorityCategory.CRITICAL);
        check("74 is HIGH", calc.categorise(74) == PriorityCategory.HIGH);
        check("50 is HIGH", calc.categorise(50) == PriorityCategory.HIGH);
        check("49 is MEDIUM", calc.categorise(49) == PriorityCategory.MEDIUM);
        check("25 is MEDIUM", calc.categorise(25) == PriorityCategory.MEDIUM);
        check("24 is LOW", calc.categorise(24) == PriorityCategory.LOW);

        IncidentManager m = manager(tempDir());
        List<RescueIncident> list = m.getIncidents();
        boolean ordered = true;
        for (int i = 1; i < list.size(); i++)
            if (list.get(i - 1).getPriority().ordinal() > list.get(i).getPriority().ordinal()) ordered = false;
        check("Critical incidents are listed first", ordered && list.get(0).getPriority() == PriorityCategory.CRITICAL);
        RescueIncident r = m.reportIncident(report("Bird", "injured", "Galle Road, Colombo", "1", "yes", "animal carrier"));
        check("A new report gets its priority automatically", r.getPriorityScore() == 87 && r.getPriority() == PriorityCategory.CRITICAL);
        check("Polymorphism: risk factors Bird 2, Reptile 3, Mammal 4",
                Animal.create("bird", "x", "injured").getRiskFactor() == 2
                        && Animal.create("reptile", "x", "injured").getRiskFactor() == 3
                        && Animal.create("mammal", "x", "injured").getRiskFactor() == 4);
    }

    static void exceptionTests() throws Exception {
        System.out.println("\n[Exceptions - the 9 cases of the brief]");
        final IncidentManager m = manager(tempDir());
        expectThrows("1. Invalid animal type", InvalidDataException.class,
                () -> m.reportIncident(report("Fish", "injured", "Lake Road", "1", "no", "")));
        expectThrows("2. Invalid priority information (no animals)", InvalidDataException.class,
                () -> new PriorityCalculator().calculateScore(
                        new RescueIncident("INC-X", new ArrayList<Animal>(), "Place", LocationRisk.LOW, false,
                                new ArrayList<String>(), new ArrayList<Equipment>(), "077")));
        expectThrows("3. Missing location", InvalidDataException.class,
                () -> m.reportIncident(report("Bird", "injured", "  ", "1", "no", "")));
        expectThrows("4. Invalid team information (max incidents 0)", InvalidDataException.class,
                () -> new RescueTeam("T9", Arrays.asList("A"), Arrays.asList("Bird"), Arrays.asList("first aid"),
                        new ArrayList<Equipment>(), TeamStatus.AVAILABLE, 0));
        expectThrows("4b. Invalid team information (animal category Fish)", InvalidDataException.class,
                () -> new RescueTeam("T9", Arrays.asList("A"), Arrays.asList("Fish"), Arrays.asList("first aid"),
                        new ArrayList<Equipment>(), TeamStatus.AVAILABLE, 1));
        expectThrows("5. Duplicate team ID", DuplicateIdException.class, () -> m.registerTeam(
                new RescueTeam("T001", Arrays.asList("A"), Arrays.asList("Bird"), Arrays.asList("first aid"),
                        new ArrayList<Equipment>(), TeamStatus.AVAILABLE, 1)));

        Path dup = tempDir();
        List<String> lines = Files.readAllLines(dup.resolve("incidents.csv"));
        lines.add(lines.get(1));
        Files.write(dup.resolve("incidents.csv"), lines);
        expectThrows("5b. Duplicate incident ID in the CSV file", DuplicateIdException.class, () -> manager(dup));

        Path bad = tempDir();
        lines = Files.readAllLines(bad.resolve("incidents.csv"));
        lines.add("INC-0099,Bird,INJURED,abc,Somewhere,no,LOW,,,0770000000,10,LOW,REPORTED,");
        Files.write(bad.resolve("incidents.csv"), lines);
        expectThrows("6. Invalid CSV data (bad number)", InvalidDataException.class, () -> manager(bad));

        Path bad2 = tempDir();
        lines = Files.readAllLines(bad2.resolve("incidents.csv"));
        lines.add("INC-0100,Dragon,INJURED,1,Somewhere,no,LOW,,,0770000000,10,LOW,REPORTED,");
        Files.write(bad2.resolve("incidents.csv"), lines);
        expectThrows("6b. Invalid CSV data (animal type Dragon)", InvalidDataException.class, () -> manager(bad2));

        Path header = tempDir();
        Files.write(header.resolve("incidents.csv"), Arrays.asList("wrong,heading", "INC-1,Bird"));
        expectThrows("6c. Wrong CSV heading", InvalidDataException.class, () -> manager(header));

        Path dirAsFile = tempDir();
        Files.delete(dirAsFile.resolve("incidents.csv"));
        Files.createDirectory(dirAsFile.resolve("incidents.csv"));
        expectThrows("7. File read failure", FileOperationException.class, () -> manager(dirAsFile));
        expectThrows("7b. Reports file not found", FileOperationException.class, () -> m.loadReports("no/such/file.csv"));

        Path wdir = tempDir();
        final IncidentManager wm = manager(wdir);
        Files.delete(wdir.resolve("incidents.csv"));
        Files.createDirectory(wdir.resolve("incidents.csv"));
        expectThrows("8. File write failure while reporting", FileOperationException.class,
                () -> wm.reportIncident(report("Bird", "injured", "Galle Road", "1", "no", "animal carrier")));
        check("8b. A report that could not be saved is not kept", wm.getIncidents().size() == 7);

        expectThrows("9. Assign a team that is off duty", TeamAssignmentException.class,
                () -> m.assignTeam(m.viewIncident("INC-0005"), findTeam(m, "T005")));
        expectThrows("9b. Assign a team that is full", TeamAssignmentException.class,
                () -> m.assignTeam(m.viewIncident("INC-0005"), findTeam(m, "T004")));
        final RescueIncident boat = m.reportIncident(report("Bird", "trapped", "Lake House, Kandy", "1", "no", "boat"));
        expectThrows("10. Assign a team without the required equipment", TeamAssignmentException.class,
                () -> m.assignTeam(boat, findTeam(m, "T001")));
        expectThrows("10b. Unknown incident ID", InvalidDataException.class, () -> m.viewIncident("INC-9999"));
    }

    static void workflowTests() throws Exception {
        System.out.println("\n[Workflow: report -> search -> assign -> status -> report]");
        Path dir = tempDir();
        IncidentManager m = manager(dir);
        check("Teams workload is rebuilt from the incidents (T003 = 1, T004 = full)",
                findTeam(m, "T003").getCurrentWorkload() == 1 && findTeam(m, "T004").getStatus() == TeamStatus.ASSIGNED);

        RescueIncident inc = m.reportIncident(report("Bird", "injured", "Test Lane, Colombo", "1", "no", "animal carrier"));
        check("New incident gets the next free ID", inc.getIncidentId().equals("INC-0008"));
        List<RescueTeam> found = m.searchTeams(inc);
        check("Search finds the bird team T001 only", found.size() == 1 && found.get(0).getTeamId().equals("T001"));
        RescueTeam t1 = findTeam(m, "T001");
        m.assignTeam(inc, t1);
        check("Assigning sets ASSIGNED and raises the team workload",
                inc.getStatus() == IncidentStatus.ASSIGNED && "T001".equals(inc.getAssignedTeamId()) && t1.getCurrentWorkload() == 1);
        expectThrows("Status change ASSIGNED -> REPORTED is not allowed", InvalidDataException.class,
                () -> m.updateStatus(inc, IncidentStatus.REPORTED));
        m.updateStatus(inc, IncidentStatus.IN_PROGRESS);
        m.updateStatus(inc, IncidentStatus.COMPLETED);
        check("Completing the incident releases the team", t1.getCurrentWorkload() == 0 && t1.getStatus() == TeamStatus.AVAILABLE);

        IncidentManager again = manager(dir);
        check("Changes survive a reload from the CSV file",
                again.viewIncident("INC-0008").getStatus() == IncidentStatus.COMPLETED
                        && "T001".equals(again.viewIncident("INC-0008").getAssignedTeamId()));

        expectThrows("Completing an unassigned incident is not allowed", InvalidDataException.class,
                () -> m.updateStatus(m.viewIncident("INC-0005"), IncidentStatus.COMPLETED));

        RescueIncident pendingOne = m.viewIncident("INC-0007");
        check("No suitable team -> PENDING_ASSIGNMENT",
                m.searchTeams(pendingOne).isEmpty() && pendingOne.getStatus() == IncidentStatus.PENDING_ASSIGNMENT);

        String text = m.generateReport();
        check("Report has completed and pending parts",
                text.contains("COMPLETED INCIDENTS") && text.contains("PENDING INCIDENTS") && Files.exists(dir.resolve("report.txt")));

        Path empty = Files.createTempDirectory("rescue-empty");
        IncidentManager em = manager(empty);
        expectThrows("Report with no incidents", InvalidDataException.class, () -> em.generateReport());
        check("Missing CSV files are created with a heading", Files.exists(empty.resolve("incidents.csv")));

        Path rb = tempDir();
        IncidentManager rbm = manager(rb);
        Files.delete(rb.resolve("incidents.csv"));
        Files.createDirectory(rb.resolve("incidents.csv"));
        RescueIncident i5 = rbm.viewIncident("INC-0005");
        RescueTeam rt1 = findTeam(rbm, "T001");
        try { rbm.assignTeam(i5, rt1); check("Rollback test (no exception)", false); }
        catch (FileOperationException e) {
            check("Failed save undoes the assignment", i5.isPending() && i5.getAssignedTeamId() == null && rt1.getCurrentWorkload() == 0);
        }
    }

    static void fileTests() throws Exception {
        System.out.println("\n[File integrity]");
        Path dir = tempDir();
        IncidentManager m = manager(dir);
        m.reportIncident(report("Mammal", "trapped", "Hospital Road, \"Block A\", Kalubowila", "2", "yes", "net, animal carrier"));
        IncidentManager again = manager(dir);
        RescueIncident i = again.viewIncident("INC-0008");
        check("Commas and quotes in a location survive save and load", i.getLocation().equals("Hospital Road, \"Block A\", Kalubowila"));
        check("Equipment list and 2 animals survive", i.getRequiredEquipment().size() == 2 && i.getAnimalCount() == 2);
        check("Old rows are not lost", again.getIncidents().size() == 8);

        Path nn = tempDir();
        String content = new String(Files.readAllBytes(nn.resolve("incidents.csv"))).trim();
        Files.write(nn.resolve("incidents.csv"), content.getBytes());
        manager(nn).reportIncident(report("Bird", "injured", "Marine Drive", "1", "no", ""));
        check("Appending to a file without a final line break works", manager(nn).getIncidents().size() == 8);

        RescueTeam team = new RescueTeam("T010", Arrays.asList("A One", "B Two"), Arrays.asList("Bird", "reptile"),
                Arrays.asList("first aid"), Arrays.asList(new Equipment("net", "General")), TeamStatus.AVAILABLE, 2);
        m.registerTeam(team);
        RescueTeam loaded = findTeam(manager(dir), "T010");
        check("A registered team is saved and loaded again", loaded != null && loaded.getAnimalCategories().equals(Arrays.asList("Bird", "Reptile")));
    }

    static void concurrencyTests() throws Exception {
        System.out.println("\n[Threads]");
        for (int round = 1; round <= 2; round++) {
            final Path dir = tempDir();
            final IncidentManager m = manager(dir);
            final List<String[]> reports = new ArrayList<>();
            for (int n = 0; n < 40; n++)
                reports.add(report(n % 3 == 0 ? "Bird" : n % 3 == 1 ? "Mammal" : "Reptile", "injured", "Road " + n + ", Colombo", "1", "yes", "animal carrier"));
            quiet(() -> m.reportIncidentsConcurrently(reports));
            Set<String> ids = new HashSet<>();
            for (RescueIncident i : m.getIncidents()) ids.add(i.getIncidentId());
            IncidentManager again = manager(dir);
            check("Round " + round + ": 40 reports saved with no duplicate IDs (47 in total)", ids.size() == 47 && m.getIncidents().size() == 47);
            check("Round " + round + ": the CSV file is intact after the threads", again.getIncidents().size() == 47);
        }

        final Path dir = tempDir();
        final IncidentManager m = manager(dir);
        quiet(() -> m.reportIncidentsConcurrently(Arrays.asList(
                report("Bird", "injured", "Marine Drive", "1", "yes", ""),
                report("Fish", "injured", "Lake", "1", "no", ""),
                report("Bird", "trapped", "", "1", "no", ""))));
        check("Invalid reports are rejected, the valid one is saved (8 incidents)", m.getIncidents().size() == 8);

        quiet(() -> m.searchAllPending());
        check("Threaded search: the incident that needs a boat is PENDING_ASSIGNMENT",
                m.viewIncident("INC-0007").getStatus() == IncidentStatus.PENDING_ASSIGNMENT);
        check("Threaded search: INC-0005 (a team exists) is not changed",
                m.viewIncident("INC-0005").getStatus() == IncidentStatus.REPORTED);

        final List<RescueIncident> some = m.getIncidents();
        for (RescueIncident i : some) i.setPriority(0, PriorityCategory.LOW);
        quiet(() -> new PriorityCalculator().calculateAll(some));
        PriorityCalculator calc = new PriorityCalculator();
        boolean same = true;
        for (RescueIncident i : some) if (i.getPriorityScore() != calc.calculateScore(i)) same = false;
        check("Threaded priority calculation gives the same scores", same);
    }
}
