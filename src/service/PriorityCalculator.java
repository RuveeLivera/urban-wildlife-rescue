package service;

import enums.AnimalCondition;
import enums.LocationRisk;
import enums.PriorityCategory;
import exception.InvalidDataException;
import model.RescueIncident;

import java.util.ArrayList;
import java.util.List;

public class PriorityCalculator {

    public int calculateScore(RescueIncident incident)
            throws InvalidDataException {

        if (incident == null) {
            throw new InvalidDataException(
                    "Invalid priority information: no incident."
            );
        }

        String id = incident.getIncidentId();
        if (incident.getLocation() == null
                || incident.getLocation().trim().isEmpty()) {
            throw new InvalidDataException(
                    "Cannot calculate priority of " + id + ": location is missing."
            );
        }
        if (incident.getAnimals().isEmpty()) {
            throw new InvalidDataException(
                    "Invalid priority information for " + id + ": there are no animals."
            );
        }

        if (incident.getAnimalCount() < 1) {
            throw new InvalidDataException(
                    "Invalid priority information for " + id + ": number of animals must be at least 1."
            );
        }

        int score = 0;

        AnimalCondition condition = incident.getFirstAnimal().getCondition();

        if (condition == AnimalCondition.INJURED) {
            score += 30;
        }
        else if (condition == AnimalCondition.TRAPPED) {
            score += 25;
        }
        else if (condition == AnimalCondition.DISPLACED) {
            score += 15;
        }
        else if (condition == AnimalCondition.ABANDONED) {
            score += 10;
        }

        if (incident.isImmediateDanger()) {
            score += 30;
        }

        if (incident.getAnimalCount() > 3) {
            score += 15;
        }
        else if (incident.getAnimalCount() >= 2) {
            score += 10;
        }

        if (incident.getLocationRisk() == LocationRisk.HIGH) {
            score += 25;
        }
        else if (incident.getLocationRisk() == LocationRisk.MEDIUM) {
            score += 10;
        }

        // Animal risk factor (Bird 2, Reptile 3, Mammal 4)
        score += incident.getFirstAnimal().getRiskFactor();

        if (score > 100) {
            score = 100;
        }

        return score;
    }

    public PriorityCategory categorise(int score) {

        if (score >= 75) {
            return PriorityCategory.CRITICAL;
        }
        else if (score >= 50) {
            return PriorityCategory.HIGH;
        }
        else if (score >= 25) {
            return PriorityCategory.MEDIUM;
        }
        else {
            return PriorityCategory.LOW;
        }
    }


    public void calculateAll(List<RescueIncident> list)
            throws InvalidDataException {

        List<PriorityTask> tasks = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();

        int number = 1;
        for (RescueIncident incident : list) {
            PriorityTask task = new PriorityTask(incident, this);
            Thread thread = new Thread(task, "PriorityThread-" + number);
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

        String problems = "";
        for (PriorityTask task : tasks) {
            if (task.getError() != null) {
                problems = problems + task.getError() + "  ";
            }
        }

        if (!problems.isEmpty()) {
            throw new InvalidDataException(
                    "Priority could not be calculated: " + problems.trim()
            );
        }
    }
}
