package service;

import database.DBConnection;
import enums.IncidentStatus;
import enums.LocationRisk;
import enums.PriorityCategory;
import enums.TeamStatus;
import exception.DuplicateIdException;
import exception.FileOperationException;
import exception.InvalidDataException;
import exception.RescueException;
import model.Animal;
import model.Equipment;
import model.RescueIncident;
import model.RescueTeam;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/*
 * FILE HANDLING with I/O streams (BufferedReader and BufferedWriter).
 * The methods are "synchronized": only ONE thread at a time can use them,
 * so two threads can never mix their lines in the same file.
 *
 * incidents.csv columns:
 *   incidentId, animalType, condition, animalCount, location, immediateDanger,
 *   locationRisk, requiredEquipment, requiredSkills, reporterContact,
 *   priorityScore, priority, status, assignedTeamId
 *
 * teams.csv columns:
 *   teamId, members, animalCategories, rescueSkills, equipment, status, maxIncidents
 *
 * In a list field the items are separated by ';'
 */
public class FileManager {

    private static final String INCIDENT_HEADER =
            "incidentId,animalType,condition,animalCount,location,"
                    + "immediateDanger,locationRisk,requiredEquipment,"
                    + "requiredSkills,reporterContact,priorityScore,"
                    + "priority,status,assignedTeamId";

    private static final String TEAM_HEADER =
            "teamId,members,animalCategories,rescueSkills,equipment,"
                    + "status,maxIncidents";

    private String incidentFile;
    private String teamFile;
    private String reportFile;

    // true = use MySQL (with the CSV files as a fallback), false = CSV only.
    // Main switches it on. The tests leave it off, so they use temporary files.
    private boolean useDatabase = false;

    public void setUseDatabase(boolean useDatabase) {
        this.useDatabase = useDatabase;
    }

    // Constructor
    public FileManager(String incidentFile,
                       String teamFile,
                       String reportFile) {

        this.incidentFile = incidentFile;
        this.teamFile = teamFile;
        this.reportFile = reportFile;
    }

    // =====================================================
    //  LOADING
    // =====================================================

    // Read incidents.csv. A wrong row or a repeated ID throws an exception.
    public synchronized List<RescueIncident> loadIncidents()
            throws RescueException {

        List<String> lines = readDataLines(incidentFile, INCIDENT_HEADER);
        List<RescueIncident> incidents = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {

            int lineNumber = i + 2;             // line 1 is the heading
            String line = lines.get(i);

            if (line.trim().isEmpty()) {
                continue;                       // skip empty lines
            }

            RescueIncident incident = lineToIncident(line, lineNumber);

            // Duplicate ID check
            for (RescueIncident other : incidents) {

                if (other.getIncidentId().equalsIgnoreCase(
                        incident.getIncidentId())) {

                    throw new DuplicateIdException(
                            "Line " + lineNumber + ": incident ID "
                                    + incident.getIncidentId()
                                    + " is repeated."
                    );
                }
            }

            incidents.add(incident);
        }

        return incidents;
    }

    // Load the teams. With the database switched on we read MySQL;
    // if the database cannot be used, we read teams.csv instead.
    public synchronized List<RescueTeam> loadTeams()
            throws RescueException {

        if (!useDatabase) {
            return loadTeamsFromCsv();
        }

        try {
            return loadTeamsFromDatabase();
        } catch (FileOperationException e) {
            System.out.println("WARNING: " + e.getMessage());
            System.out.println("Using the CSV file " + teamFile + " instead.");
            return loadTeamsFromCsv();
        }
    }

    // Read the teams from the MySQL table rescue_teams.
    // In the table the list fields use ';' like the CSV file.
    private List<RescueTeam> loadTeamsFromDatabase()
            throws RescueException {

        List<RescueTeam> teams = new ArrayList<>();

        String sql = "SELECT team_id, team_members, animal_categories, "
                + "rescue_skills, equipment, status, max_incidents "
                + "FROM rescue_teams";

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {

                List<Equipment> equipment = new ArrayList<>();

                for (String name : splitList(rs.getString("equipment"))) {
                    equipment.add(new Equipment(name, "General"));
                }

                RescueTeam team = new RescueTeam(
                        rs.getString("team_id"),
                        splitList(rs.getString("team_members")),
                        splitList(rs.getString("animal_categories")),
                        splitList(rs.getString("rescue_skills")),
                        equipment,
                        toTeamStatus(rs.getString("status")),
                        rs.getInt("max_incidents"));

                teams.add(team);
            }

        } catch (SQLException e) {
            throw new FileOperationException(
                    "Could not load the teams from the database: "
                            + e.getMessage()
            );
        }

        return teams;
    }

    // Read teams.csv. A wrong row or a repeated ID throws an exception.
    // (the old way, kept as a fallback when the database is not available)
    public synchronized List<RescueTeam> loadTeamsFromCsv()
            throws RescueException {

        List<String> lines = readDataLines(teamFile, TEAM_HEADER);
        List<RescueTeam> teams = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {

            int lineNumber = i + 2;
            String line = lines.get(i);

            if (line.trim().isEmpty()) {
                continue;
            }

            RescueTeam team = lineToTeam(line, lineNumber);

            for (RescueTeam other : teams) {

                if (other.getTeamId().equalsIgnoreCase(team.getTeamId())) {

                    throw new DuplicateIdException(
                            "Line " + lineNumber + ": team ID "
                                    + team.getTeamId() + " is repeated."
                    );
                }
            }

            teams.add(team);
        }

        return teams;
    }

    // Read a file of raw incoming reports (one String[] for each line).
    // Used for the concurrent processing of many reports.
    public synchronized List<String[]> loadReports(String fileName)
            throws RescueException {

        File file = new File(fileName);

        if (!file.exists()) {
            throw new FileOperationException(
                    "File not found: " + fileName
            );
        }

        List<String[]> reports = new ArrayList<>();

        try (BufferedReader reader =
                     new BufferedReader(new FileReader(file))) {

            String line;
            boolean firstLine = true;

            while ((line = reader.readLine()) != null) {

                if (firstLine) {
                    firstLine = false;

                    if (line.toLowerCase().startsWith("animaltype")) {
                        continue;               // skip the heading
                    }
                }

                if (!line.trim().isEmpty()) {
                    reports.add(splitCsvLine(line).toArray(new String[0]));
                }
            }

        } catch (IOException e) {
            throw new FileOperationException(
                    "Could not read " + fileName + ": " + e.getMessage()
            );
        }

        return reports;
    }

    // =====================================================
    //  SAVING
    // =====================================================

    // Add ONE new incident at the end of incidents.csv
    public synchronized void saveIncident(RescueIncident incident)
            throws FileOperationException {

        appendLine(incidentFile, INCIDENT_HEADER, incidentToLine(incident));
    }

    // Add ONE new team at the end of teams.csv
    public synchronized void saveTeam(RescueTeam team)
            throws FileOperationException {

        appendLine(teamFile, TEAM_HEADER, teamToLine(team));
    }

    // Write the whole incidents.csv again
    // (used after a status change or a team assignment)
    public synchronized void saveAllIncidents(List<RescueIncident> incidents)
            throws FileOperationException {

        List<String> lines = new ArrayList<>();
        lines.add(INCIDENT_HEADER);

        for (RescueIncident incident : incidents) {
            lines.add(incidentToLine(incident));
        }

        writeAllLines(incidentFile, lines);
    }

    // Save the text report
    public synchronized void writeReport(String report)
            throws FileOperationException {

        File file = new File(reportFile);
        makeParentFolder(file);

        try (BufferedWriter writer =
                     new BufferedWriter(new FileWriter(file))) {

            writer.write(report);

        } catch (IOException e) {
            throw new FileOperationException(
                    "Could not write the report " + reportFile
                            + ": " + e.getMessage()
            );
        }
    }

    // =====================================================
    //  ONE CSV LINE  <->  ONE OBJECT
    // =====================================================

    private RescueIncident lineToIncident(String line, int lineNumber)
            throws RescueException {

        try {
            List<String> f = splitCsvLine(line);

            if (f.size() != 14) {
                throw new InvalidDataException(
                        "expected 14 columns but found " + f.size()
                );
            }

            String id = f.get(0).trim();
            int count = toNumber(f.get(3), "number of animals");

            if (count < 1) {
                throw new InvalidDataException(
                        "number of animals must be at least 1"
                );
            }

            // Rebuild the animals (INC-0001-A1, INC-0001-A2 ...)
            List<Animal> animals = new ArrayList<>();

            for (int n = 1; n <= count; n++) {
                animals.add(Animal.create(f.get(1), id + "-A" + n, f.get(2)));
            }

            boolean danger = toYesNo(f.get(5));
            LocationRisk risk = toLocationRisk(f.get(6));

            List<Equipment> equipment = new ArrayList<>();

            for (String name : splitList(f.get(7))) {
                equipment.add(new Equipment(name, "General"));
            }

            List<String> skills = splitList(f.get(8));

            int score = toNumber(f.get(10), "priority score");
            PriorityCategory priority = toPriority(f.get(11));
            IncidentStatus status = toIncidentStatus(f.get(12));

            String teamId = f.get(13).trim();

            if (teamId.isEmpty()) {
                teamId = null;
            }

            if ((status == IncidentStatus.ASSIGNED
                    || status == IncidentStatus.IN_PROGRESS)
                    && teamId == null) {

                throw new InvalidDataException(
                        "status " + status + " needs a team ID"
                );
            }

            RescueIncident incident = new RescueIncident(
                    id, animals, f.get(4), risk, danger,
                    skills, equipment, f.get(9));

            incident.setPriority(score, priority);
            incident.setStatus(status);
            incident.assignTeam(teamId);

            return incident;

        } catch (InvalidDataException e) {
            // Add the line number so the user knows where the mistake is
            throw new InvalidDataException(
                    "Line " + lineNumber + " of " + incidentFile
                            + ": " + e.getMessage()
            );
        }
    }

    private RescueTeam lineToTeam(String line, int lineNumber)
            throws RescueException {

        try {
            List<String> f = splitCsvLine(line);

            if (f.size() != 7) {
                throw new InvalidDataException(
                        "expected 7 columns but found " + f.size()
                );
            }

            List<Equipment> equipment = new ArrayList<>();

            for (String name : splitList(f.get(4))) {
                equipment.add(new Equipment(name, "General"));
            }

            return new RescueTeam(
                    f.get(0),
                    splitList(f.get(1)),
                    splitList(f.get(2)),
                    splitList(f.get(3)),
                    equipment,
                    toTeamStatus(f.get(5)),
                    toNumber(f.get(6), "maximum incidents"));

        } catch (InvalidDataException e) {
            throw new InvalidDataException(
                    "Line " + lineNumber + " of " + teamFile
                            + ": " + e.getMessage()
            );
        }
    }

    private String incidentToLine(RescueIncident i) {

        String teamId = i.getAssignedTeamId();

        if (teamId == null) {
            teamId = "";
        }

        String danger = "no";

        if (i.isImmediateDanger()) {
            danger = "yes";
        }

        String[] fields = {
                i.getIncidentId(),
                i.getFirstAnimal().getAnimalType(),
                i.getFirstAnimal().getCondition().name(),
                String.valueOf(i.getAnimalCount()),
                i.getLocation(),
                danger,
                i.getLocationRisk().name(),
                joinList(i.getRequiredEquipment()),
                joinList(i.getRequiredSkills()),
                i.getReporterContact(),
                String.valueOf(i.getPriorityScore()),
                i.getPriority().name(),
                i.getStatus().name(),
                teamId
        };

        return makeCsvLine(fields);
    }

    private String teamToLine(RescueTeam t) {

        String[] fields = {
                t.getTeamId(),
                joinList(t.getMembers()),
                joinList(t.getAnimalCategories()),
                joinList(t.getRescueSkills()),
                joinList(t.getEquipment()),
                t.getStatus().name(),
                String.valueOf(t.getMaxIncidents())
        };

        return makeCsvLine(fields);
    }

    // =====================================================
    //  TEXT -> ENUM (a wrong text throws InvalidDataException)
    // =====================================================

    private LocationRisk toLocationRisk(String text)
            throws InvalidDataException {

        try {
            return LocationRisk.valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException(
                    "invalid location risk: '" + text + "'"
            );
        }
    }

    private PriorityCategory toPriority(String text)
            throws InvalidDataException {

        try {
            return PriorityCategory.valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException(
                    "invalid priority: '" + text + "'"
            );
        }
    }

    private IncidentStatus toIncidentStatus(String text)
            throws InvalidDataException {

        try {
            return IncidentStatus.valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException(
                    "invalid incident status: '" + text + "'"
            );
        }
    }

    private TeamStatus toTeamStatus(String text)
            throws InvalidDataException {

        try {
            return TeamStatus.valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException(
                    "invalid team status: '" + text + "'"
            );
        }
    }

    private int toNumber(String text, String what)
            throws InvalidDataException {

        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new InvalidDataException(
                    "invalid " + what + ": '" + text + "'"
            );
        }
    }

    private boolean toYesNo(String text)
            throws InvalidDataException {

        if (text.trim().equalsIgnoreCase("yes")) {
            return true;
        }

        if (text.trim().equalsIgnoreCase("no")) {
            return false;
        }

        throw new InvalidDataException(
                "immediate danger must be yes or no, not '" + text + "'"
        );
    }

    // =====================================================
    //  SMALL HELPERS
    // =====================================================

    // Read all lines of a CSV file except the heading.
    // A missing file is created with its heading.
    private List<String> readDataLines(String fileName, String header)
            throws RescueException {

        File file = new File(fileName);
        List<String> lines = new ArrayList<>();

        if (!file.exists()) {
            List<String> first = new ArrayList<>();
            first.add(header);
            writeAllLines(fileName, first);
            return lines;
        }

        try (BufferedReader reader =
                     new BufferedReader(new FileReader(file))) {

            String firstLine = reader.readLine();

            if (firstLine == null) {
                return lines;                   // empty file
            }

            // remove a hidden BOM character if there is one
            firstLine = firstLine.replace("\uFEFF", "").trim();

            if (!firstLine.equalsIgnoreCase(header)) {
                throw new InvalidDataException(
                        "Invalid CSV heading in " + fileName
                                + ". Expected: " + header
                );
            }

            String line;

            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }

        } catch (IOException e) {
            throw new FileOperationException(
                    "Could not read " + fileName + ": " + e.getMessage()
            );
        }

        return lines;
    }

    private void writeAllLines(String fileName, List<String> lines)
            throws FileOperationException {

        File file = new File(fileName);
        makeParentFolder(file);

        try (BufferedWriter writer =
                     new BufferedWriter(new FileWriter(file))) {

            for (String line : lines) {
                writer.write(line);
                writer.newLine();
            }

        } catch (IOException e) {
            throw new FileOperationException(
                    "Could not write " + fileName + ": " + e.getMessage()
            );
        }
    }

    private void appendLine(String fileName, String header, String line)
            throws FileOperationException {

        File file = new File(fileName);

        if (!file.exists()) {
            List<String> first = new ArrayList<>();
            first.add(header);
            writeAllLines(fileName, first);
        }

        try {
            boolean needNewLine = !endsWithNewLine(file);

            // true = add to the end of the file
            try (BufferedWriter writer =
                         new BufferedWriter(new FileWriter(file, true))) {

                if (needNewLine) {
                    writer.newLine();       // the old last line had no line break
                }

                writer.write(line);
                writer.newLine();
            }

        } catch (IOException e) {
            throw new FileOperationException(
                    "Could not write to " + fileName + ": " + e.getMessage()
            );
        }
    }

    private boolean endsWithNewLine(File file) throws IOException {

        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {

            if (raf.length() == 0) {
                return true;
            }

            raf.seek(raf.length() - 1);
            int last = raf.read();

            return last == '\n' || last == '\r';
        }
    }

    private void makeParentFolder(File file) {

        File parent = file.getAbsoluteFile().getParentFile();

        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
    }

    // "a;b;c"  ->  [a, b, c]
    private List<String> splitList(String text) {

        List<String> list = new ArrayList<>();

        for (String part : text.split(";")) {

            if (!part.trim().isEmpty()) {
                list.add(part.trim());
            }
        }

        return list;
    }

    // [a, b, c]  ->  "a;b;c"
    private String joinList(List<?> items) {

        String result = "";

        for (int i = 0; i < items.size(); i++) {

            if (i > 0) {
                result = result + ";";
            }

            result = result + items.get(i);
        }

        return result;
    }

    // Split one CSV line into fields. A field in "quotes" may contain commas.
    private List<String> splitCsvLine(String line) {

        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean insideQuotes = false;

        for (int i = 0; i < line.length(); i++) {

            char c = line.charAt(i);

            if (insideQuotes) {

                if (c == '"') {

                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');    // "" inside quotes = one quote
                        i++;
                    }
                    else {
                        insideQuotes = false;
                    }
                }
                else {
                    current.append(c);
                }
            }
            else if (c == '"') {
                insideQuotes = true;
            }
            else if (c == ',') {
                fields.add(current.toString().trim());
                current = new StringBuilder();
            }
            else {
                current.append(c);
            }
        }

        fields.add(current.toString().trim());

        return fields;
    }

    // Join fields into one CSV line. A field with a comma or a quote gets "quotes".
    private String makeCsvLine(String[] fields) {

        String line = "";

        for (int i = 0; i < fields.length; i++) {

            String field = fields[i];

            if (field == null) {
                field = "";
            }

            if (field.contains(",") || field.contains("\"")) {
                field = "\"" + field.replace("\"", "\"\"") + "\"";
            }

            if (i > 0) {
                line = line + ",";
            }

            line = line + field;
        }

        return line;
    }
}
