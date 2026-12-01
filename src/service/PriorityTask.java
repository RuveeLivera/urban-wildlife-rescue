package service;

import exception.InvalidDataException;
import model.RescueIncident;

/*
 * THREAD TASK: the job of ONE thread = calculate the priority of ONE incident.
 * It implements Runnable, so a Thread can run it:  new Thread(task).start()
 */
public class PriorityTask implements Runnable {

    private RescueIncident incident;
    private PriorityCalculator calculator;
    private String error = null;        // stays null if everything is fine

    public PriorityTask(RescueIncident incident,
                        PriorityCalculator calculator) {

        this.incident = incident;
        this.calculator = calculator;
    }

    // This method runs inside the new thread
    @Override
    public void run() {

        try {
            int score = calculator.calculateScore(incident);
            incident.setPriority(score, calculator.categorise(score));

            System.out.println("  [" + Thread.currentThread().getName()
                    + "] priority of " + incident.getIncidentId()
                    + " = " + score + " (" + incident.getPriority() + ")");

        } catch (InvalidDataException e) {
            error = incident.getIncidentId() + ": " + e.getMessage();
        }
    }

    public String getError() {
        return error;
    }
}
