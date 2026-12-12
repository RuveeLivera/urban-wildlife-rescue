package service;

import exception.InvalidDataException;
import model.RescueIncident;

public class ReportTask implements Runnable {

    private String[] data;
    private int number;
    private IncidentManager manager;
    private RescueIncident incident = null;
    private String error = null;

    public ReportTask(String[] data, int number, IncidentManager manager) {

        this.data = data;
        this.number = number;
        this.manager = manager;
    }

    @Override
    public void run() {

        try {
            incident = manager.createIncident(data);

            System.out.println("  [" + Thread.currentThread().getName() + "] report " + number + " is valid -> " + incident.getIncidentId());

        } catch (InvalidDataException e) {
            error = e.getMessage();
            System.out.println("  [" + Thread.currentThread().getName() + "] report " + number + " REJECTED: " + error);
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
