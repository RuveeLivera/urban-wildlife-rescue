package service;

import enums.AnimalCondition;
import enums.LocationRisk;
import enums.PriorityCategory;
import exception.InvalidDataException;
import model.RescueIncident;

import java.util.ArrayList;
import java.util.List;

public class PriorityCalculator {

    /*
     * Score = condition points   (injured 30, trapped 25, displaced 15, abandoned 10)
     *       + immediate danger   (30)
     *       + number of animals  (2 animals = 10, more than 3 animals = 15)
     *       + location risk      (low 0, medium 10, high 25)
     *       + animal risk factor (bird 2, reptile 3, mammal 4)
     * The score is never more than 100.
     */
    public int calculateScore(RescueIncident incident)
            throws InvalidDataException {

        // Check that the priority information is valid
        if (incident == null) {
            throw new InvalidDataException(
                    "Invalid priority information: no incident."
            );
        }

        String id = incident.getIncidentId();

        if (incident.getLocation() == null
                || incident.getLocation().trim().isEmpty()) {
            throw new InvalidDataException(
                    "Cannot calculate priority of " + id
                            + ": location is missing."
            );
        }

        if (incident.getAnimals().isEmpty()) {
            throw new InvalidDataException(
                    "Invalid priority information for " + id
                            + ": there are no animals."
            );
        }

        if (incident.getAnimalCount() < 1) {
            throw new InvalidDataException(
                    "Invalid priority information for " + id
                            + ": number of animals must be at least 1."
            );
        }

        int score = 0;

        // Animal condition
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

        // Immediate danger
        if (incident.isImmediateDanger()) {
            score += 30;
        }

        // Number of animals
        if (incident.getAnimalCount() > 3) {
            score += 15;
        }
        else if (incident.getAnimalCount() >= 2) {
            score += 10;
        }

        // Location risk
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

    // Convert a score into a priority category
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

    /*
     * CONCURRENCY: calculates the priority of MANY incidents at the same time.
     * One thread for each incident (see PriorityTask).
     */
    public void calculateAll(List<RescueIncident> list)
            throws InvalidDataException {

        List<PriorityTask> tasks = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();

        // 1. Start one thread for each incident
        int number = 1;

        for (RescueIncident incident : list) {

            PriorityTask task = new PriorityTask(incident, this);
            Thread thread = new Thread(task, "PriorityThread-" + number);

            tasks.add(task);
            threads.add(thread);

            thread.start();
            number++;
        }

        // 2. Wait until every thread has finished (join)
        for (Thread thread : threads) {

            try {
                thread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        // 3. If a thread found a problem, report it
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
