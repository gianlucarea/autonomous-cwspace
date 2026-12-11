package it.univaq.seas.daoImpl;

import it.univaq.seas.Config;
import it.univaq.seas.dao.RoomDao;
import it.univaq.seas.model.RoomData;
import it.univaq.seas.utilities.Utility;
import org.influxdb.InfluxDB;
import org.influxdb.InfluxDBFactory;
import org.influxdb.dto.Query;
import org.influxdb.dto.QueryResult;
import org.influxdb.dto.QueryResult.Result;
import org.influxdb.dto.QueryResult.Series;

import java.util.ArrayList;
import java.util.List;

/**
 * @author gianlucarea
 */
public class RoomDaoImpl implements RoomDao {

    private final InfluxDB influxDBConnection;

    public RoomDaoImpl() {
        this.influxDBConnection = InfluxDBFactory.connect(Config.influxUrl(), Config.influxUser(), Config.influxPassword());
        Runtime.getRuntime().addShutdownHook(new Thread(influxDBConnection::close));
    }

    @Override
    public List<String> getRoomsWithBatteryLessThan(int battery_level) {
        List<String> topics = new ArrayList<>();
        String command = "SELECT last(batteryLevel) FROM room WHERE roomId != 0 AND batteryLevel <=" + battery_level + " AND status= 1 GROUP BY  topic";
        QueryResult queryResult = influxDBConnection.query(new Query(command, Config.influxDatabase()));

        if(!queryResult.getResults().isEmpty()){
            List<Result> series = queryResult.getResults();
            for(Result result : series){
                if(result.getSeries() != null && !result.getSeries().isEmpty()){
                    for (Series singleSerie : result.getSeries()){
                        if(singleSerie.getTags().containsKey("topic")){
                            topics.add(singleSerie.getTags().get("topic"));
                        }
                    }
                }
            }
        }
        return topics;
    }

    @Override
    public List<String> getRoomsWithBatteryGreaterThan(int battery_level) {
        List<String> topics = new ArrayList<>();
        String command = "SELECT last(batteryLevel) FROM room WHERE roomId != 0 AND batteryLevel >=" + battery_level + " AND status= 1 GROUP BY  topic";
        QueryResult queryResult = influxDBConnection.query(new Query(command, Config.influxDatabase()));

        if(!queryResult.getResults().isEmpty()){
            List<Result> series = queryResult.getResults();
            for(Result result : series){
                if(result.getSeries() != null && !result.getSeries().isEmpty()){
                    for (Series singleSerie : result.getSeries()){
                        if(singleSerie.getTags().containsKey("topic")){
                            topics.add(singleSerie.getTags().get("topic"));
                        }
                    }
                }
            }
        }
        return topics;
    }

    @Override
    public int checkEnergyConsuptionAdaptation() {
        String command = "SELECT roomId, last(energyDemand), batteryOutput FROM room WHERE status = 1 GROUP BY topic";
        QueryResult queryResult = influxDBConnection.query(new Query(command, Config.influxDatabase()));

        if(!queryResult.getResults().isEmpty()){
            List<Result> series = queryResult.getResults();
            for(Result result : series){
                if(result.getSeries() != null && !result.getSeries().isEmpty()){
                    List<List<Object>> tuples = new ArrayList<>();
                    for (Series singleSerie : result.getSeries()) {
                        tuples.add(singleSerie.getValues().get(0));
                    }
                    return gridOutputIfOverloaded(tuples);
                }
            }
        }
        return 0;
    }

    /**
     * Each tuple is the latest row of one room: index 1 = roomId, 2 = energyDemand, 3 = batteryOutput.
     * Room 0 is the grid. Returns the grid output when some room's demand reaches its fair share
     * (grid output / number of rooms), otherwise 0.
     */
    static int gridOutputIfOverloaded(List<List<Object>> tuples) {
        Integer mainOutput = null;
        for (List<Object> tuple : tuples) {
            if (Utility.intcast(tuple.get(1)) == 0) {
                mainOutput = Utility.intcast(tuple.get(3));
                break;
            }
        }
        if (mainOutput == null) return 0;

        for (List<Object> tuple : tuples) {
            Integer roomId = Utility.intcast(tuple.get(1));
            Integer energyDemand = Utility.intcast(tuple.get(2));
            if (roomId != 0 && energyDemand >= (mainOutput / (tuples.size() - 1))) {
                return mainOutput;
            }
        }
        return 0;
    }

    @Override
    public List<RoomData> getRoomData() {
        String command = "SELECT last(*) FROM room WHERE roomId != 0 AND time >= now() - 7d GROUP BY topic";
        List<RoomData> rooms = new ArrayList<>();
        QueryResult queryResult = influxDBConnection.query(new Query(command, Config.influxDatabase()));

        if(!queryResult.getResults().isEmpty()){
            for (Result series: queryResult.getResults()){
                for(Series singleSeries: series.getSeries()){
                    List<Object> tuple = singleSeries.getValues().get(0);
                    RoomData temporaryRoom = new RoomData();
                    int roomId = Utility.intcast(tuple.get(6));
                    if(roomId != 0){
                        temporaryRoom.setTopic(singleSeries.getTags().get("topic"));
                        temporaryRoom.setBatteryCapacity(Utility.intcast(tuple.get(1)));
                        temporaryRoom.setBatteryInput(Utility.intcast(tuple.get(2)));
                        temporaryRoom.setBatteryLevel(Utility.intcast(tuple.get(3)));
                        temporaryRoom.setBatteryOutput(Utility.intcast(tuple.get(4)));
                        temporaryRoom.setEnergyDemand(Utility.intcast(tuple.get(5)));
                        temporaryRoom.setSockets(Utility.intcast(tuple.get(7)));
                        temporaryRoom.setStatus(Utility.booleanCast(tuple.get(8)));
                        temporaryRoom.setRoomName("room"+roomId);
                        rooms.add(temporaryRoom);
                    }
                }
            }
        }
        return rooms;
    }
}
