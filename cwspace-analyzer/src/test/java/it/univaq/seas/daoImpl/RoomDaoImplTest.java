package it.univaq.seas.daoImpl;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoomDaoImplTest {

    /** Row layout used by the Influx query: [time, roomId, energyDemand, batteryOutput]. */
    private static List<Object> row(Object roomId, Object demand, Object output) {
        return Arrays.<Object>asList("t", roomId, demand, output);
    }

    @Test
    void returnsGridOutputWhenARoomReachesItsFairShare() {
        // grid 5000, two rooms -> fair share 2500
        List<List<Object>> rows = Arrays.asList(row(0, 0, 5000), row(1, 2500.0, 100), row(2, 10, 100));
        assertEquals(5000, RoomDaoImpl.gridOutputIfOverloaded(rows));
    }

    @Test
    void returnsZeroWhenEveryRoomIsBelowItsFairShare() {
        List<List<Object>> rows = Arrays.asList(row(0, 0, 5000), row(1, 2499, 100), row(2, 10, 100));
        assertEquals(0, RoomDaoImpl.gridOutputIfOverloaded(rows));
    }

    @Test
    void returnsZeroWithoutAGridRow() {
        List<List<Object>> rows = Arrays.asList(row(1, 9999, 100), row(2, 9999, 100));
        assertEquals(0, RoomDaoImpl.gridOutputIfOverloaded(rows));
    }

    @Test
    void gridAloneIsNotOverloaded() {
        assertEquals(0, RoomDaoImpl.gridOutputIfOverloaded(Collections.singletonList(row(0, 0, 5000))));
    }

    @Test
    void acceptsNumbersAsDoublesAndStrings() {
        List<List<Object>> rows = Arrays.asList(row("0", "0", "4000"), row(1.0, "4000", 1.0));
        assertEquals(4000, RoomDaoImpl.gridOutputIfOverloaded(rows));
    }
}
