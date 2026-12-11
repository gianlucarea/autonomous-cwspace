package it.univaq.seas.controller;

import it.univaq.seas.model.RoomData;
import it.univaq.seas.model.RoomDataRegression;
import it.univaq.seas.utility.Utility;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class EnergyServiceTest {

    private static RoomDataRegression room(int id, boolean status, Integer... history) {
        RoomDataRegression r = new RoomDataRegression();
        r.setRoomId(id);
        r.setTopic("home/sensors/room" + id);
        r.setStatus(status);
        r.setEnergyDemandHistory(Arrays.asList(history));
        return r;
    }

    @Test
    void predictorExtrapolatesAPerfectLine() {
        // y = 2x + 1 over x = 0..4, next point x = 5
        List<Integer> x = Arrays.asList(0, 1, 2, 3, 4);
        List<Integer> y = Arrays.asList(1, 3, 5, 7, 9);
        assertEquals(11.0, Utility.valuePredictor(x, y, 5), 1e-9);
    }

    @Test
    void predictorOnAFlatSeriesReturnsThatValue() {
        List<Integer> x = Arrays.asList(0, 1, 2);
        List<Integer> y = Arrays.asList(50, 50, 50);
        assertEquals(50.0, Utility.valuePredictor(x, y, 3), 1e-9);
    }

    @Test
    void predictorWithASinglePointIsNaN() {
        // documents the degenerate case: no guard, the caller's intValue() turns it into 0
        assertEquals(Double.NaN, Utility.valuePredictor(Collections.singletonList(0), Collections.singletonList(100), 1));
    }

    @Test
    void policyPlansOnPredictedDemandPlusTwentyPercent() {
        // history 100,200,300 predicts 400 for the next bucket -> 400 + 20% = 480
        List<RoomDataRegression> rooms = Arrays.asList(room(1, true, 100, 200, 300));

        List<RoomData> plan = EnergyService.energyConsumptionPredPolicy(rooms, 100000);

        assertEquals(1, plan.size());
        assertEquals(480, plan.get(0).getBatteryOutput());
    }

    @Test
    void policySkipsGridAndInactiveRooms() {
        List<RoomDataRegression> rooms = Arrays.asList(
                room(0, true, 100, 200, 300), room(1, false, 100, 200, 300), room(2, true, 100, 200, 300));

        List<RoomData> plan = EnergyService.energyConsumptionPredPolicy(rooms, 100000);

        assertEquals(1, plan.size());
        assertEquals(2, plan.get(0).getRoomId());
    }

    @Test
    void statusPolicySwitchesOffNamedRooms() {
        // the real call site passes plain RoomData (cloneObject cannot copy the history list)
        RoomData r = new RoomData();
        r.setTopic("home/sensors/room1");
        r.setStatus(true);
        r.setBatteryInput(40);

        List<RoomData> plan = EnergyService.energyStatusPolicy(Collections.singletonList(r),
                Collections.singletonList("home/sensors/room1"));

        assertEquals(1, plan.size());
        assertFalse(plan.get(0).isStatus());
        assertEquals(0, plan.get(0).getBatteryInput());
    }

    @Test
    void plannedOutputNeverExceedsGridOutput() {
        List<RoomDataRegression> rooms = Arrays.asList(room(1, true, 1000, 1000, 1000), room(2, true, 1000, 1000, 1000));

        List<RoomData> plan = EnergyService.energyConsumptionPredPolicy(rooms, 1000);

        assertEquals(1000, plan.stream().mapToInt(RoomData::getBatteryOutput).sum());
    }
}
