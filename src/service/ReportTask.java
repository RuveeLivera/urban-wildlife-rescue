package service;

import exception.InvalidDataException;
import model.RescueIncident;

/*
 * THREAD TASK: the job of ONE thread = check ONE incoming report
 * and create the incident. (The incident is saved later, after all threads finish.)
 */
public class ReportTask implements Runnable {

    private String[] data;                      // one raw report
    private int number;                         // report number 1, 2, 3 ...
    private IncidentManager manager;
    private RescueIncident incident = null;     // stays null if the report is invalid
    private String error = null;

    public ReportTask(String[] data, int number, IncidentManager manager) {

        this.data = data;
        this.number = number;
        this.manager = manager;
    }

    // This method runs inside the new thread
    @Override
    public void run() {

        try {
            incident = manager.createIncident(data);

            System.out.println("  [" + Thread.currentThread().getName()
                    + "] report " + number + " is valid -> "
                    + incident.getIncidentId());

        } catch (InvalidDataException e) {
            error = e.getMessage();

            System.out.println("  [" + Thread.currentThread().getName()
                    + "] report " + number + " REJECTED: " + error);
        }
    }

    public RescueIncident getIncident() {
        return incident;
    }

    public String getError() {
        return error;
    }

    public int getNumber() {
        return number;
    }
}
