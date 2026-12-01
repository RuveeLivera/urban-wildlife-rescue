package service;

import model.RescueIncident;
import model.RescueTeam;

import java.util.ArrayList;
import java.util.List;

// THREAD TASK: the job of ONE thread = search suitable teams for ONE incident
public class TeamSearchTask implements Runnable {

    private RescueIncident incident;
    private TeamMatcher matcher;
    private List<RescueTeam> result = new ArrayList<>();

    public TeamSearchTask(RescueIncident incident, TeamMatcher matcher) {

        this.incident = incident;
        this.matcher = matcher;
    }

    // This method runs inside the new thread
    @Override
    public void run() {

        result = matcher.findTeams(incident);

        String names = "";

        for (RescueTeam team : result) {
            names = names + team.getTeamId() + " ";
        }

        if (names.isEmpty()) {
            names = "NO SUITABLE TEAM";
        }

        System.out.println("  [" + Thread.currentThread().getName() + "] "
                + incident.getIncidentId() + " (" + incident.getPriority()
                + ") -> " + names.trim());
    }

    public RescueIncident getIncident() {
        return incident;
    }

    public List<RescueTeam> getResult() {
        return result;
    }
}
