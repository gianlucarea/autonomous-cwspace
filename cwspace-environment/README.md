# cwspace-environment

The **managed system**: a Node.js/Express simulator of the coworking space. Node-RED polls it over HTTP and relays actuator commands back.

## Rooms

Defined in [config/default.json](config/default.json), loaded with `config`. Id 0 is the grid (battery only); ids 1-5 are rooms.

| Room | Sockets | Battery capacity | Initial level |
|------|---------|------------------|---------------|
| `room-1` | 50 | 100 | 50 |
| `room-2` | 75 | 100 | 45 |
| `room-3` | 45 | 100 | 80 |
| `room-4` | 4 | 100 | 95 |
| `room-5` | 200 | 100 | 95 |

Each socket draws up to 25 W (`controllers/energy.js`). Battery level, input and output drift randomly in the simulation loop (`controllers/battery.js`).

## REST API (port 8000)

| Method | Path | Notes |
|--------|------|-------|
| GET | `/home/sensors/<name>/energy` | Total demand and socket count |
| GET | `/home/sensors/<name>/energy/:socket` | One socket, 400 if it doesn't exist |
| GET | `/home/sensors/<name>/battery` | `level`, `input`, `output`, `status` |
| POST | `/home/sensors/<name>/battery/setBatteryOutput` | Body `{"value": N}` |
| POST | `/home/sensors/<name>/status` | Body `{"value": 0 or 1}`; also sets `input` to the same value |
| GET | `/home/sensors/room/battery` | Grid (room 0), fixed 5000 in/out |

`<name>` is `room-1` ... `room-5`. These are the endpoints Node-RED calls from `node-red-data/flows.json`.

## Run

```bash
npm install
node index.js            # http://localhost:8000
```

In compose it is the `web` service. There are no tests.
