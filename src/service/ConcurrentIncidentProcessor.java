package service;

import model.RescueIncident;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ConcurrentIncidentProcessor {

    private ExecutorService executor =
            Executors.newFixedThreadPool(3);

    public void processIncident(RescueIncident incident) {

        executor.submit(() -> {

            PriorityCalculator calculator =
                    new PriorityCalculator();

            calculator.calculatePriority(incident);

            System.out.println(
                    "Incident " + incident.getIncidentId()
                            + " processed by "
                            + Thread.currentThread().getName()
            );
        });
    }

    public void shutdown() {
        executor.shutdown();
    }
}