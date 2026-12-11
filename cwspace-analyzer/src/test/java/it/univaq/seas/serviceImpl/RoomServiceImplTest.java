package it.univaq.seas.serviceImpl;

import it.univaq.seas.model.RoomData;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoomServiceImplTest {

    private static RoomData room(String topic, int sockets, int demand, int batteryLevel, boolean status) {
        RoomData r = new RoomData();
        r.setTopic(topic);
        r.setSockets(sockets);
        r.setEnergyDemand(demand);
        r.setBatteryLevel(batteryLevel);
        r.setStatus(status);
        return r;
    }

    @Test
    void healthyRoomIsLeftAlone() {
        List<RoomData> rooms = Collections.singletonList(room("room1", 10, 499, 50, true));
        assertTrue(RoomServiceImpl.roomsToDisable(rooms).isEmpty());
    }

    @Test
    void demandAtLimitDisablesRoom() {
        // limit is sockets * 50, inclusive
        RoomData atLimit = room("room1", 10, 500, 50, true);
        assertEquals(Collections.singletonList(atLimit), RoomServiceImpl.roomsToDisable(Collections.singletonList(atLimit)));
    }

    @Test
    void emptyBatteryDisablesRoom() {
        RoomData empty = room("room2", 10, 10, 0, true);
        List<RoomData> result = RoomServiceImpl.roomsToDisable(Collections.singletonList(empty));
        assertEquals(1, result.size());
        assertSame(empty, result.get(0));
    }

    @Test
    void alreadyDisabledRoomIsNotReported() {
        List<RoomData> rooms = Arrays.asList(room("room1", 10, 900, 50, false), room("room2", 10, 10, 0, false));
        assertTrue(RoomServiceImpl.roomsToDisable(rooms).isEmpty());
    }

    @Test
    void roomMatchingBothRulesIsReportedOnce() {
        List<RoomData> rooms = Collections.singletonList(room("room1", 1, 100, 0, true));
        assertEquals(1, RoomServiceImpl.roomsToDisable(rooms).size());
    }
}
