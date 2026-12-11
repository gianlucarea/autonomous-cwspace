package it.univaq.seas.job;

import it.univaq.seas.service.RoomService;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * @author gianlucarea
 */
public class Scheduler {

    private static final long PERIOD_SECONDS = 10;

    public static void schedule(RoomService roomService) {
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        executor.scheduleAtFixedRate(new EnergyConsuptionAdaptation(roomService), 0, PERIOD_SECONDS, TimeUnit.SECONDS);
    }

}
