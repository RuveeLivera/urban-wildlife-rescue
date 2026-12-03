import enums.*;
import exception.*;
import model.*;
import service.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;


public class AllTests {

    interface Body { void run() throws Exception; }


    static final String[] INCIDENTS = {
            "incidentId,animalType,condition,animalCount,location,immediateDanger,locationRisk,requiredEquipment,requiredSkills,reporterContact,priorityScore,priority,status,assignedTeamId",
            "INC-0001,Bird,INJURED,1,\"Galle Road, Colombo 03\",yes,HIGH,animal carrier,bird handling;first aid,0771234567,87,CRITICAL,COMPLETED,T001",
            "INC-0002,Mammal,TRAPPED,2,\"Viharamahadevi Park, Colombo 07\",no,LOW,net;animal carrier,mammal handling;trapped rescue,0719876543,39,MEDIUM,COMPLETED,T003",
            "INC-0003,Reptile,TRAPPED,1,\"Drainage canal near Kandy Road, Kelaniya\",yes,HIGH,snake tongs;animal carrier,reptile handling;trapped rescue,0765558899,83,CRITICAL,IN_PROGRESS,T002",
            "INC-0004,Mammal,INJURED,1,\"Bandaranaike Mawatha, Colombo 10\",no,HIGH,animal carrier,mammal handling;first aid,0752223344,59,HIGH,ASSIGNED,T003",
            "INC-0005,Bird,ABANDONED,3,\"Backyard garden, Dehiwala\",no,LOW,animal carrier,bird handling;hand rearing,0701122334,22,LOW,REPORTED,",
            "INC-0006,Bird,TRAPPED,1,\"Tall tree near railway line, Maradana\",yes,HIGH,climbing equipment;animal carrier,bird handling;trapped rescue,0778889900,82,CRITICAL,ASSIGNED,T004",
            "INC-0007,Mammal,TRAPPED,1,\"Flooded culvert, Baseline Road, Borella\",yes,HIGH,boat;animal carrier,mammal handling;trapped rescue,0714455667,84,CRITICAL,PENDING_ASSIGNMENT,"
    };

    static final String[] TEAMS = {
            "teamId,members,animalCategories,rescueSkills,equipment,status,maxIncidents",
            "T001,Nimal Perera;Kasun Silva,Bird,first aid;bird handling;trapped rescue;relocation;hand rearing,climbing equipment;animal carrier;net,AVAILABLE,2",
            "T002,Dilani Fernando;Ruwan Jayasinghe,Reptile,first aid;reptile handling;trapped rescue;relocation,snake tongs;animal carrier;gloves,AVAILABLE,2",
            "T003,Saman Kumara;Ayesha Rahman;Tharindu Bandara,Mammal,first aid;mammal handling;trapped rescue;relocation;hand rearing,animal carrier;net;climbing equipment;rope,AVAILABLE,3",
            "T004,Priya Wickrama;Malik Hassan,Bird;Mammal;Reptile,first aid;bird handling;mammal handling;reptile handling;trapped rescue;relocation,animal carrier;ladder;climbing equipment,AVAILABLE,1",
            "T005,Kamal Gunawardena,Bird;Mammal,first aid;bird handling;mammal handling,animal carrier,UNAVAILABLE,1"
    };


    static int number = 0, passed = 0, failed = 0;
    static final List<String> failures = new ArrayList<>();

    static void test(String name, Body body) {
        number++;
        String label = String.format("Test %02d: %s", number, name);
        try {
            body.run();
            passed++;
            System.out.println("  PASS  " + label);
        } catch (Throwable t) {
            failed++;
            String why = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
            failures.add(label + "  [" + why + "]");
            System.out.println("  FAIL  " + label + "   <- " + why);
        }
    }

    static void assertTrue(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static void expectThrows(Class<?> type, Body body) {
        try {
            body.run();
        } catch (Exception e) {
            if (!type.isInstance(e))
                throw new AssertionError("expected " + type.getSimpleName() + " but got " + e.getClass().getSimpleName());
            return;
        }
        throw new AssertionError("expected " + type.getSimpleName() + " but nothing was thrown");
    }

    // ---------- helpers ----------

    /** A fresh temp folder holding the baseline incidents.csv and teams.csv. */
    static Path fresh() throws IOException {
        Path dir = Files.createTempDirectory("rescue-test");
        Files.write(dir.resolve("incidents.csv"), Arrays.asList(INCIDENTS));
        Files.write(dir.resolve("teams.csv"), Arrays.asList(TEAMS));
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

    static IncidentManager freshManager() throws Exception { return manager(fresh()); }

    static String[] report(String type, String cond, String loc, String count, String danger, String needs) {
        return new String[]{type, cond, loc, count, danger, needs, "0771112222"};
    }

    static RescueIncident incident(String cond, int count, boolean danger, LocationRisk risk, String type) throws Exception {
        List<Animal> animals = new ArrayList<>();
        for (int i = 0; i < count; i++) animals.add(Animal.create(type, "A" + i, cond));
        return new RescueIncident("INC-T", animals, "Somewhere", risk, danger,
                new ArrayList<String>(), new ArrayList<Equipment>(), "0770000000");
    }

    static RescueTeam newTeam(String id, String category, int max) throws Exception {
        return new RescueTeam(id, Arrays.asList("A"), Arrays.asList(category), Arrays.asList("first aid"),
                new ArrayList<Equipment>(), TeamStatus.AVAILABLE, max);
    }

    static RescueTeam findTeam(IncidentManager m, String id) {
        for (RescueTeam t : m.getTeams()) if (t.getTeamId().equals(id)) return t;
        return null;
    }

    /** Turns incidents.csv into a folder so every write to it fails. */
    static void breakIncidentFile(Path dir) throws IOException {
        Files.delete(dir.resolve("incidents.csv"));
        Files.createDirectory(dir.resolve("incidents.csv"));
    }

    static void quiet(Body a) throws Exception {          // hides the thread messages
        PrintStream old = System.out;
        System.setOut(new PrintStream(new OutputStream() { public void write(int b) { } }));
        try { a.run(); } finally { System.setOut(old); }
    }

    static List<String[]> fortyReports() {
        List<String[]> reports = new ArrayList<>();
        for (int n = 0; n < 40; n++)
            reports.add(report(n % 3 == 0 ? "Bird" : n % 3 == 1 ? "Mammal" : "Reptile", "injured",
                    "Road " + n + ", Colombo", "1", "yes", "animal carrier"));
        return reports;
    }

    static void threadRound(int round) {
        test("Round " + round + ": 40 threaded reports -> 47 incidents, no duplicate IDs", () -> {
            Path dir = fresh();
            final IncidentManager m = manager(dir);
            final List<String[]> reports = fortyReports();
            quiet(() -> m.reportIncidentsConcurrently(reports));
            Set<String> ids = new HashSet<>();
            for (RescueIncident i : m.getIncidents()) ids.add(i.getIncidentId());
            assertTrue(ids.size() == 47 && m.getIncidents().size() == 47,
                    "unique ids=" + ids.size() + ", incidents=" + m.getIncidents().size());
        });
        test("Round " + round + ": CSV file is intact after the threads (47 rows reload)", () -> {
            Path dir = fresh();
            final IncidentManager m = manager(dir);
            final List<String[]> reports = fortyReports();
            quiet(() -> m.reportIncidentsConcurrently(reports));
            int reloaded = manager(dir).getIncidents().size();
            assertTrue(reloaded == 47, "reloaded " + reloaded);
        });
    }

    // ---------- the 56 test cases ----------

    public static void main(String[] args) throws Exception {
        java.util.logging.Logger.getLogger("").setLevel(java.util.logging.Level.OFF);

        System.out.println("\n===== PRIORITY  (tests 1-12) =====");
        final PriorityCalculator calc = new PriorityCalculator();
        test("Injured bird, danger, high risk = 87", () ->
                assertTrue(calc.calculateScore(incident("injured", 1, true, LocationRisk.HIGH, "Bird")) == 87, "score is not 87"));
        test("Displaced bird, no danger, low risk = 17", () ->
                assertTrue(calc.calculateScore(incident("displaced", 1, false, LocationRisk.LOW, "Bird")) == 17, "score is not 17"));
        test("Score is never more than 100", () ->
                assertTrue(calc.calculateScore(incident("injured", 5, true, LocationRisk.HIGH, "Mammal")) == 100, "score is not capped at 100"));
        test("75 is CRITICAL", () -> assertTrue(calc.categorise(75) == PriorityCategory.CRITICAL, "wrong category"));
        test("74 is HIGH",     () -> assertTrue(calc.categorise(74) == PriorityCategory.HIGH, "wrong category"));
        test("50 is HIGH",     () -> assertTrue(calc.categorise(50) == PriorityCategory.HIGH, "wrong category"));
        test("49 is MEDIUM",   () -> assertTrue(calc.categorise(49) == PriorityCategory.MEDIUM, "wrong category"));
        test("25 is MEDIUM",   () -> assertTrue(calc.categorise(25) == PriorityCategory.MEDIUM, "wrong category"));
        test("24 is LOW",      () -> assertTrue(calc.categorise(24) == PriorityCategory.LOW, "wrong category"));
        test("Critical incidents are listed first", () -> {
            List<RescueIncident> list = freshManager().getIncidents();
            for (int i = 1; i < list.size(); i++)
                assertTrue(list.get(i - 1).getPriority().ordinal() <= list.get(i).getPriority().ordinal(), "list is not sorted by priority");
            assertTrue(list.get(0).getPriority() == PriorityCategory.CRITICAL, "first incident is not CRITICAL");
        });
        test("A new report gets its priority automatically (87, CRITICAL)", () -> {
            RescueIncident r = freshManager().reportIncident(report("Bird", "injured", "Galle Road, Colombo", "1", "yes", "animal carrier"));
            assertTrue(r.getPriorityScore() == 87 && r.getPriority() == PriorityCategory.CRITICAL,
                    "got " + r.getPriorityScore() + " " + r.getPriority());
        });
        test("Polymorphism: risk factors Bird 2, Reptile 3, Mammal 4", () ->
                assertTrue(Animal.create("bird", "x", "injured").getRiskFactor() == 2
                        && Animal.create("reptile", "x", "injured").getRiskFactor() == 3
                        && Animal.create("mammal", "x", "injured").getRiskFactor() == 4, "wrong risk factor"));

        System.out.println("\n===== EXCEPTIONS  (tests 13-30) =====");
        test("Invalid animal type -> InvalidDataException", () -> {
            final IncidentManager m = freshManager();
            expectThrows(InvalidDataException.class, () -> m.reportIncident(report("Fish", "injured", "Lake Road", "1", "no", "")));
        });
        test("Invalid priority information (no animals) -> InvalidDataException", () ->
                expectThrows(InvalidDataException.class, () -> new PriorityCalculator().calculateScore(
                        new RescueIncident("INC-X", new ArrayList<Animal>(), "Place", LocationRisk.LOW, false,
                                new ArrayList<String>(), new ArrayList<Equipment>(), "077"))));
        test("Missing location -> InvalidDataException", () -> {
            final IncidentManager m = freshManager();
            expectThrows(InvalidDataException.class, () -> m.reportIncident(report("Bird", "injured", "  ", "1", "no", "")));
        });
        test("Invalid team information (max incidents 0) -> InvalidDataException", () ->
                expectThrows(InvalidDataException.class, () -> newTeam("T9", "Bird", 0)));
        test("Invalid team information (animal category Fish) -> InvalidDataException", () ->
                expectThrows(InvalidDataException.class, () -> newTeam("T9", "Fish", 1)));
        test("Duplicate team ID -> DuplicateIdException", () -> {
            final IncidentManager m = freshManager();
            expectThrows(DuplicateIdException.class, () -> m.registerTeam(newTeam("T001", "Bird", 1)));
        });
        test("Duplicate incident ID in the CSV file -> DuplicateIdException", () -> {
            final Path dup = fresh();
            List<String> lines = Files.readAllLines(dup.resolve("incidents.csv"));
            lines.add(lines.get(1));
            Files.write(dup.resolve("incidents.csv"), lines);
            expectThrows(DuplicateIdException.class, () -> manager(dup));
        });
        test("Invalid CSV data (bad number) -> InvalidDataException", () -> {
            final Path bad = fresh();
            List<String> lines = Files.readAllLines(bad.resolve("incidents.csv"));
            lines.add("INC-0099,Bird,INJURED,abc,Somewhere,no,LOW,,,0770000000,10,LOW,REPORTED,");
            Files.write(bad.resolve("incidents.csv"), lines);
            expectThrows(InvalidDataException.class, () -> manager(bad));
        });
        test("Invalid CSV data (animal type Dragon) -> InvalidDataException", () -> {
            final Path bad = fresh();
            List<String> lines = Files.readAllLines(bad.resolve("incidents.csv"));
            lines.add("INC-0100,Dragon,INJURED,1,Somewhere,no,LOW,,,0770000000,10,LOW,REPORTED,");
            Files.write(bad.resolve("incidents.csv"), lines);
            expectThrows(InvalidDataException.class, () -> manager(bad));
        });
        test("Wrong CSV heading -> InvalidDataException", () -> {
            final Path header = fresh();
            Files.write(header.resolve("incidents.csv"), Arrays.asList("wrong,heading", "INC-1,Bird"));
            expectThrows(InvalidDataException.class, () -> manager(header));
        });
        test("File read failure -> FileOperationException", () -> {
            final Path dir = fresh();
            breakIncidentFile(dir);
            expectThrows(FileOperationException.class, () -> manager(dir));
        });
        test("Reports file not found -> FileOperationException", () -> {
            final IncidentManager m = freshManager();
            expectThrows(FileOperationException.class, () -> m.loadReports("no/such/file.csv"));
        });
        test("File write failure while reporting -> FileOperationException", () -> {
            Path dir = fresh();
            final IncidentManager wm = manager(dir);
            breakIncidentFile(dir);
            expectThrows(FileOperationException.class,
                    () -> wm.reportIncident(report("Bird", "injured", "Galle Road", "1", "no", "animal carrier")));
        });
        test("A report that could not be saved is not kept (still 7 incidents)", () -> {
            Path dir = fresh();
            final IncidentManager wm = manager(dir);
            breakIncidentFile(dir);
            try { wm.reportIncident(report("Bird", "injured", "Galle Road", "1", "no", "animal carrier")); } catch (FileOperationException expected) { }
            assertTrue(wm.getIncidents().size() == 7, "incidents = " + wm.getIncidents().size());
        });
        test("Assign a team that is off duty -> TeamAssignmentException", () -> {
            final IncidentManager m = freshManager();
            expectThrows(TeamAssignmentException.class, () -> m.assignTeam(m.viewIncident("INC-0005"), findTeam(m, "T005")));
        });
        test("Assign a team that is full -> TeamAssignmentException", () -> {
            final IncidentManager m = freshManager();
            expectThrows(TeamAssignmentException.class, () -> m.assignTeam(m.viewIncident("INC-0005"), findTeam(m, "T004")));
        });
        test("Assign a team without the required equipment -> TeamAssignmentException", () -> {
            final IncidentManager m = freshManager();
            final RescueIncident boat = m.reportIncident(report("Bird", "trapped", "Lake House, Kandy", "1", "no", "boat"));
            expectThrows(TeamAssignmentException.class, () -> m.assignTeam(boat, findTeam(m, "T001")));
        });
        test("Unknown incident ID -> InvalidDataException", () -> {
            final IncidentManager m = freshManager();
            expectThrows(InvalidDataException.class, () -> m.viewIncident("INC-9999"));
        });

        System.out.println("\n===== WORKFLOW  (tests 31-43) =====");
        test("Team workload is rebuilt from the incidents (T003 = 1, T004 = full)", () -> {
            IncidentManager m = freshManager();
            assertTrue(findTeam(m, "T003").getCurrentWorkload() == 1, "T003 workload is " + findTeam(m, "T003").getCurrentWorkload());
            assertTrue(findTeam(m, "T004").getStatus() == TeamStatus.ASSIGNED, "T004 is " + findTeam(m, "T004").getStatus());
        });
        test("New incident gets the next free ID (INC-0008)", () -> {
            RescueIncident inc = freshManager().reportIncident(report("Bird", "injured", "Test Lane, Colombo", "1", "no", "animal carrier"));
            assertTrue(inc.getIncidentId().equals("INC-0008"), "got " + inc.getIncidentId());
        });
        test("Search finds the bird team T001 only", () -> {
            IncidentManager m = freshManager();
            RescueIncident inc = m.reportIncident(report("Bird", "injured", "Test Lane, Colombo", "1", "no", "animal carrier"));
            List<RescueTeam> found = m.searchTeams(inc);
            assertTrue(found.size() == 1 && found.get(0).getTeamId().equals("T001"), "found " + found.size() + " team(s)");
        });
        test("Assigning sets ASSIGNED and raises the team workload", () -> {
            IncidentManager m = freshManager();
            RescueIncident inc = m.reportIncident(report("Bird", "injured", "Test Lane, Colombo", "1", "no", "animal carrier"));
            RescueTeam t1 = findTeam(m, "T001");
            m.assignTeam(inc, t1);
            assertTrue(inc.getStatus() == IncidentStatus.ASSIGNED && "T001".equals(inc.getAssignedTeamId()) && t1.getCurrentWorkload() == 1,
                    "status=" + inc.getStatus() + " team=" + inc.getAssignedTeamId() + " workload=" + t1.getCurrentWorkload());
        });
        test("Status change ASSIGNED -> REPORTED is not allowed -> InvalidDataException", () -> {
            final IncidentManager m = freshManager();
            final RescueIncident inc = m.reportIncident(report("Bird", "injured", "Test Lane, Colombo", "1", "no", "animal carrier"));
            m.assignTeam(inc, findTeam(m, "T001"));
            expectThrows(InvalidDataException.class, () -> m.updateStatus(inc, IncidentStatus.REPORTED));
        });
        test("Completing the incident releases the team", () -> {
            IncidentManager m = freshManager();
            RescueIncident inc = m.reportIncident(report("Bird", "injured", "Test Lane, Colombo", "1", "no", "animal carrier"));
            RescueTeam t1 = findTeam(m, "T001");
            m.assignTeam(inc, t1);
            m.updateStatus(inc, IncidentStatus.IN_PROGRESS);
            m.updateStatus(inc, IncidentStatus.COMPLETED);
            assertTrue(t1.getCurrentWorkload() == 0 && t1.getStatus() == TeamStatus.AVAILABLE,
                    "workload=" + t1.getCurrentWorkload() + " status=" + t1.getStatus());
        });
        test("Changes survive a reload from the CSV file", () -> {
            Path dir = fresh();
            IncidentManager m = manager(dir);
            RescueIncident inc = m.reportIncident(report("Bird", "injured", "Test Lane, Colombo", "1", "no", "animal carrier"));
            m.assignTeam(inc, findTeam(m, "T001"));
            m.updateStatus(inc, IncidentStatus.IN_PROGRESS);
            m.updateStatus(inc, IncidentStatus.COMPLETED);
            RescueIncident back = manager(dir).viewIncident("INC-0008");
            assertTrue(back.getStatus() == IncidentStatus.COMPLETED && "T001".equals(back.getAssignedTeamId()),
                    "status=" + back.getStatus() + " team=" + back.getAssignedTeamId());
        });
        test("Completing an unassigned incident is not allowed -> InvalidDataException", () -> {
            final IncidentManager m = freshManager();
            expectThrows(InvalidDataException.class, () -> m.updateStatus(m.viewIncident("INC-0005"), IncidentStatus.COMPLETED));
        });
        test("No suitable team -> PENDING_ASSIGNMENT", () -> {
            IncidentManager m = freshManager();
            RescueIncident pendingOne = m.viewIncident("INC-0007");
            assertTrue(m.searchTeams(pendingOne).isEmpty(), "a team was found");
            assertTrue(pendingOne.getStatus() == IncidentStatus.PENDING_ASSIGNMENT, "status is " + pendingOne.getStatus());
        });
        test("Report has completed and pending parts and is written to report.txt", () -> {
            Path dir = fresh();
            String text = manager(dir).generateReport();
            assertTrue(text.contains("COMPLETED INCIDENTS") && text.contains("PENDING INCIDENTS"), "sections missing");
            assertTrue(Files.exists(dir.resolve("report.txt")), "report.txt not created");
        });
        test("Report with no incidents -> InvalidDataException", () -> {
            final IncidentManager em = manager(Files.createTempDirectory("rescue-empty"));
            expectThrows(InvalidDataException.class, () -> em.generateReport());
        });
        test("Missing CSV files are created with a heading", () -> {
            Path empty = Files.createTempDirectory("rescue-empty");
            manager(empty);
            assertTrue(Files.exists(empty.resolve("incidents.csv")), "incidents.csv not created");
        });
        test("Failed save undoes the assignment (rollback)", () -> {
            Path rb = fresh();
            IncidentManager rbm = manager(rb);
            breakIncidentFile(rb);
            RescueIncident i5 = rbm.viewIncident("INC-0005");
            RescueTeam rt1 = findTeam(rbm, "T001");
            try { rbm.assignTeam(i5, rt1); throw new AssertionError("no exception was thrown"); }
            catch (FileOperationException e) {
                assertTrue(i5.isPending() && i5.getAssignedTeamId() == null && rt1.getCurrentWorkload() == 0, "assignment was not undone");
            }
        });

        System.out.println("\n===== FILE INTEGRITY  (tests 44-48) =====");
        final String tricky = "Hospital Road, \"Block A\", Kalubowila";
        test("Commas and quotes in a location survive save and load", () -> {
            Path dir = fresh();
            manager(dir).reportIncident(report("Mammal", "trapped", tricky, "2", "yes", "net, animal carrier"));
            assertTrue(manager(dir).viewIncident("INC-0008").getLocation().equals(tricky), "location changed");
        });
        test("Equipment list and 2 animals survive", () -> {
            Path dir = fresh();
            manager(dir).reportIncident(report("Mammal", "trapped", tricky, "2", "yes", "net, animal carrier"));
            RescueIncident i = manager(dir).viewIncident("INC-0008");
            assertTrue(i.getRequiredEquipment().size() == 2 && i.getAnimalCount() == 2,
                    "equipment=" + i.getRequiredEquipment().size() + " animals=" + i.getAnimalCount());
        });
        test("Old rows are not lost (8 incidents after one report)", () -> {
            Path dir = fresh();
            manager(dir).reportIncident(report("Mammal", "trapped", tricky, "2", "yes", "net, animal carrier"));
            assertTrue(manager(dir).getIncidents().size() == 8, "count = " + manager(dir).getIncidents().size());
        });
        test("Appending to a file without a final line break works", () -> {
            Path nn = fresh();
            String content = new String(Files.readAllBytes(nn.resolve("incidents.csv"))).trim();
            Files.write(nn.resolve("incidents.csv"), content.getBytes());
            manager(nn).reportIncident(report("Bird", "injured", "Marine Drive", "1", "no", ""));
            assertTrue(manager(nn).getIncidents().size() == 8, "count = " + manager(nn).getIncidents().size());
        });
        test("A registered team is saved and loaded again", () -> {
            Path dir = fresh();
            RescueTeam team = new RescueTeam("T010", Arrays.asList("A One", "B Two"), Arrays.asList("Bird", "reptile"),
                    Arrays.asList("first aid"), Arrays.asList(new Equipment("net", "General")), TeamStatus.AVAILABLE, 2);
            manager(dir).registerTeam(team);
            RescueTeam loaded = findTeam(manager(dir), "T010");
            assertTrue(loaded != null && loaded.getAnimalCategories().equals(Arrays.asList("Bird", "Reptile")), "team not reloaded correctly");
        });

        System.out.println("\n===== THREADS  (tests 49-56) =====");
        threadRound(1);
        threadRound(2);
        test("Invalid reports are rejected, the valid one is saved (8 incidents)", () -> {
            final IncidentManager m = freshManager();
            quiet(() -> m.reportIncidentsConcurrently(Arrays.asList(
                    report("Bird", "injured", "Marine Drive", "1", "yes", ""),
                    report("Fish", "injured", "Lake", "1", "no", ""),
                    report("Bird", "trapped", "", "1", "no", ""))));
            assertTrue(m.getIncidents().size() == 8, "count = " + m.getIncidents().size());
        });
        test("Threaded search: the incident that needs a boat is PENDING_ASSIGNMENT", () -> {
            final IncidentManager m = freshManager();
            quiet(() -> m.searchAllPending());
            assertTrue(m.viewIncident("INC-0007").getStatus() == IncidentStatus.PENDING_ASSIGNMENT, "status is " + m.viewIncident("INC-0007").getStatus());
        });
        test("Threaded search: INC-0005 (a team exists) is not changed", () -> {
            final IncidentManager m = freshManager();
            quiet(() -> m.searchAllPending());
            assertTrue(m.viewIncident("INC-0005").getStatus() == IncidentStatus.REPORTED, "status is " + m.viewIncident("INC-0005").getStatus());
        });
        test("Threaded priority calculation gives the same scores", () -> {
            final List<RescueIncident> some = freshManager().getIncidents();
            for (RescueIncident i : some) i.setPriority(0, PriorityCategory.LOW);
            quiet(() -> new PriorityCalculator().calculateAll(some));
            PriorityCalculator c = new PriorityCalculator();
            for (RescueIncident i : some)
                assertTrue(i.getPriorityScore() == c.calculateScore(i), i.getIncidentId() + " score differs");
        });

        System.out.println("\nResult: " + passed + " passed, " + failed + " failed (" + number + " test cases)");
        if (!failures.isEmpty()) {
            System.out.println("\nFailed tests:");
            for (String f : failures) System.out.println("  - " + f);
        }
        if (failed > 0) System.exit(1);
    }
}