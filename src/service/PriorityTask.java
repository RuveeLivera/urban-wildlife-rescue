package service;

import exception.InvalidDataException;
import model.RescueIncident;


public class PriorityTask implements Runnable {

    private RescueIncident incident;
    private PriorityCalculator calculator;
    private String error = null;

    public PriorityTask(RescueIncident incident, PriorityCalculator calculator) {

        this.incident = incident;
        this.calculator = calculator;
    }

    @Override
    public void run() {

        try {
            int score = calculator.calculateScore(incident);
            incident.setPriority(score, calculator.categorise(score));

            System.out.println("  [" + Thread.currentThread().getName() + "] priority of " + incident.getIncidentId() + " = " + score + " (" + incident.getPriority() + ")");

        } catch (InvalidDataException e) {
            error = incident.getIncidentId() + ": " + e.getMessage();
        }
    }

    public String getError() {
        return error;
    }
}
