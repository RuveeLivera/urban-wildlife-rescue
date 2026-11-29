package service;

import enums.AnimalCondition;
import enums.LocationRisk;
import enums.PriorityCategory;
import model.RescueIncident;

public class PriorityCalculator {

    // Calculate the incident score
    public int calculateScore(RescueIncident incident) {

        int score = 0;

        // Animal condition
        if (incident.getCondition() == AnimalCondition.INJURED) {
            score += 30;
        }
        else if (incident.getCondition() == AnimalCondition.TRAPPED) {
            score += 25;
        }
        else if (incident.getCondition() == AnimalCondition.DISPLACED) {
            score += 15;
        }
        else if (incident.getCondition() == AnimalCondition.ABANDONED) {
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
        if (incident.getLocationRisk() == LocationRisk.EXTREME) {
            score += 25;
        }
        else if (incident.getLocationRisk() == LocationRisk.HIGH) {
            score += 20;
        }
        else if (incident.getLocationRisk() == LocationRisk.MEDIUM) {
            score += 10;
        }

        return score;
    }

    // Convert score into priority category
    public PriorityCategory calculatePriority(
            RescueIncident incident) {

        int score = calculateScore(incident);

        incident.setPriorityScore(score);

        PriorityCategory priority;

        if (score >= 75) {
            priority = PriorityCategory.CRITICAL;
        }
        else if (score >= 50) {
            priority = PriorityCategory.HIGH;
        }
        else if (score >= 25) {
            priority = PriorityCategory.MEDIUM;
        }
        else {
            priority = PriorityCategory.LOW;
        }

        incident.setPriority(priority);

        return priority;
    }
}