package it.univaq.seas.job;

import it.univaq.seas.service.RoomService;

public class EnergyConsuptionAdaptation implements Runnable {

    private static final System.Logger LOG = System.getLogger(EnergyConsuptionAdaptation.class.getName());

    private final RoomService roomService;

    public EnergyConsuptionAdaptation(RoomService roomService) {
        this.roomService = roomService;
    }

    @Override
    public void run() {
        // Must not throw: a ScheduledExecutorService silently cancels the task after an exception,
        // and one failed InfluxDB query should not stop the loop.
        try {
            roomService.energyConsuptionAdaptation();
            roomService.setStatus();
        } catch (Exception e) {
            LOG.log(System.Logger.Level.ERROR, "Analysis cycle failed", e);
        }
    }

}
