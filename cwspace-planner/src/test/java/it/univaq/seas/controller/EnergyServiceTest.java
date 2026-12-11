package it.univaq.seas.controller;

import it.univaq.seas.model.RoomData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnergyServiceTest {

    private static RoomData room(int id, int demand, boolean status) {
        RoomData r = new RoomData();
        r.setRoomId(id);
        r.setTopic("home/sensors/room" + id);
        r.setEnergyDemand(demand);
        r.setBatteryInput(40);
        r.setStatus(status);
        return r;
    }

    private static int totalOutput(List<RoomData> rooms) {
        return rooms.stream().mapToInt(RoomData::getBatteryOutput).sum();
    }

    @Test
    void plansOnlyActiveNonGridRooms() {
        List<RoomData> rooms = Arrays.asList(room(0, 0, true), room(1, 100, true), room(2, 100, false));

        List<RoomData> plan = EnergyService.energyConsumptionPolicy(rooms, 100000);

        assertEquals(1, plan.size());
        assertEquals(1, plan.get(0).getRoomId());
    }

    @Test
    void withEnoughGridPowerEachRoomGetsDemandPlusTwentyPercent() {
        List<RoomData> rooms = Arrays.asList(room(1, 100, true), room(2, 200, true));

        List<RoomData> plan = EnergyService.energyConsumptionPolicy(rooms, 100000);

        for (RoomData r : plan) {
            assertEquals(r.getRoomId() == 1 ? 120 : 240, r.getBatteryOutput());
        }
    }

    @Test
    void whenGridIsTooSmallOutputsAreReduced() {
        List<RoomData> rooms = Arrays.asList(room(1, 1000, true), room(2, 1000, true));

        List<RoomData> plan = EnergyService.energyConsumptionPolicy(rooms, 1000);

        assertTrue(plan.stream().allMatch(r -> r.getBatteryOutput() > 0));
    }

    @Test
    void plannedOutputNeverExceedsGridOutput() {
        List<RoomData> rooms = Arrays.asList(room(1, 1000, true), room(2, 1000, true));

        List<RoomData> plan = EnergyService.energyConsumptionPolicy(rooms, 1000);

        assertTrue(totalOutput(plan) <= 1000, "planned " + totalOutput(plan));
    }

    @Test
    void statusPolicySwitchesOffOnlyTheNamedRooms() {
        RoomData r1 = room(1, 100, true);
        RoomData r2 = room(2, 100, true);
        List<RoomData> rooms = new ArrayList<>(Arrays.asList(r1, r2));

        List<RoomData> plan = EnergyService.energyStatusPolicy(rooms, Arrays.asList("home/sensors/room2"));

        assertEquals(1, plan.size());
        assertEquals(2, plan.get(0).getRoomId());
        assertFalse(plan.get(0).isStatus());
        assertEquals(0, plan.get(0).getBatteryInput());
        // the input rooms are cloned, not mutated
        assertTrue(r2.isStatus());
        assertEquals(40, r2.getBatteryInput());
    }

    @Test
    void outputsNeverDropBelowTenEvenIfGridIsTiny() {
        List<RoomData> rooms = Arrays.asList(room(1, 1000, true), room(2, 1000, true));

        List<RoomData> plan = EnergyService.energyConsumptionPolicy(rooms, 5);

        assertTrue(plan.stream().allMatch(r -> r.getBatteryOutput() == 10));
    }
}
