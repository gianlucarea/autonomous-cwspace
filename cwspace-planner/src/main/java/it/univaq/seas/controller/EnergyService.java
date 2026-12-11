package it.univaq.seas.controller;

import it.univaq.seas.model.RoomData;

import java.util.*;


import static it.univaq.seas.utility.Utility.cloneObject;

/**
 * @author gianlucarea
 */
public class EnergyService {

    public static List<RoomData> energyConsumptionPolicy(List<RoomData> rooms, int mainEnergy) {
        Map<RoomData, Integer> optimalOutput = new HashMap<>();
        int currentOutput = 0;
        List<RoomData> results = new ArrayList<>();

        for (RoomData room : rooms) {
            if (room.getRoomId() != 0 && room.isStatus()) {
                optimalOutput.put(room, room.getEnergyDemand() + (room.getEnergyDemand() / 100 * 20));
                currentOutput += room.getEnergyDemand() + (room.getEnergyDemand() / 100 * 20);
            }
        }

        // Shave 10 off each room in turn until the plan fits the grid. A room never goes below 10,
        // so stop if nothing can be reduced any more.
        boolean reduced = true;
        while (currentOutput > mainEnergy && reduced) {
            reduced = false;
            for (RoomData room : rooms) {
                if (room.getRoomId() != 0 && room.isStatus() && optimalOutput.get(room) > 10) {
                    optimalOutput.put(room, optimalOutput.get(room) - 10);
                    currentOutput -= 10;
                    reduced = true;
                    if (currentOutput <= mainEnergy) {
                        break;
                    }
                }
            }
        }

        for (RoomData room: rooms) {
            if (room.getRoomId() != 0 && room.isStatus()) {
                room.setEnergyDemand(optimalOutput.get(room));
            }
        }

        for (RoomData roomData : optimalOutput.keySet()) {
            RoomData temporaryRoom =(RoomData) cloneObject(roomData);
            int roomID = roomData.getRoomId();
            temporaryRoom.setRoomName("room"+roomID);
            temporaryRoom.setBatteryOutput(optimalOutput.get(roomData));
            results.add(temporaryRoom);
            System.out.println("OUTPUT TO SET " + temporaryRoom.getBatteryOutput());
        }
        return results;
    }


    public static List<RoomData> energyStatusPolicy(List<RoomData> rooms, List<String> topics) {
        List<RoomData> results = new ArrayList<>();
        for (RoomData room : rooms) {
            if(topics.contains(room.getTopic())) {
                RoomData local = (RoomData) cloneObject(room);
                local.setStatus(false);
                local.setBatteryInput(0);
                results.add(local);
            }
        }
        return results;
    }


}
