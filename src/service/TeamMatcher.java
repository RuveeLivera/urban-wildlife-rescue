package service;

import enums.IncidentStatus;
import model.RescueIncident;
import model.RescueTeam;

import java.util.ArrayList;
import java.util.List;

public class TeamMatcher {
    private List<RescueTeam> teams;
    public TeamMatcher(List<RescueTeam> teams) {
        this.teams = teams;
    }
    public List<RescueTeam> findTeams(RescueIncident incident) {
        List<RescueTeam> suitableTeams = new ArrayList<>();
        if (incident == null) {
            return suitableTeams;
        }
        for (RescueTeam team : teams) {


            // Check availability
            if (!team.isAvailable()) {
                continue;
            }
            // Check animal category
            if (!team.canHandle(incident.getFirstAnimal())) {
                continue;
            }
            // Check required skills
            if (!team.hasSkills(incident.getRequiredSkills())) {
                continue;
            }
            // Check required equipment
            if (!team.hasEquipment(incident.getRequiredEquipment())) {
                continue;
            }
            // Team passed all checks
            suitableTeams.add(team);
        }
        sortByWorkload(suitableTeams);
        return suitableTeams;
    }
    public void searchAll(List<RescueIncident> list) {
        List<TeamSearchTask> tasks = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();
        int number = 1;
        for (RescueIncident incident : list) {
            TeamSearchTask task = new TeamSearchTask(incident, this);
            Thread thread = new Thread(task, "SearchThread-" + number);
            tasks.add(task);
            threads.add(thread);
            thread.start();
            number++;
        }
        for (Thread thread : threads) {
            try {
                thread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        for (TeamSearchTask task : tasks) {
            if (task.getResult().isEmpty()) {
                task.getIncident().setStatus(
                        IncidentStatus.PENDING_ASSIGNMENT);
            }
        }
    }

    private void sortByWorkload(List<RescueTeam> list) {
        for (int i = 0; i < list.size() - 1; i++) {
            int best = i;
            for (int j = i + 1; j < list.size(); j++) {
                RescueTeam a = list.get(j);
                RescueTeam b = list.get(best);
                if (a.getCurrentWorkload() < b.getCurrentWorkload() || (a.getCurrentWorkload() == b.getCurrentWorkload() && a.getTeamId().compareTo(b.getTeamId()) < 0)) {
                    best = j;
                }
            }

            RescueTeam temp = list.get(i);
            list.set(i, list.get(best));
            list.set(best, temp);
        }
    }
}
