package it.univaq.seas.mqtt;

import com.hivemq.client.mqtt.MqttGlobalPublishFilter;
import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient;
import com.hivemq.client.mqtt.mqtt5.Mqtt5Client;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Thin wrapper over the HiveMQ MQTT 5 client: one long-lived connection that reconnects by itself
 * and re-subscribes after every reconnect (the session is clean, so the broker forgets subscriptions).
 * Subscriptions are exact topics, not wildcards, and must be registered before {@link #connect()}.
 */
public final class MqttBus implements AutoCloseable {

    private static final System.Logger LOG = System.getLogger(MqttBus.class.getName());

    private final Mqtt5AsyncClient client;
    private final Map<String, BiConsumer<String, String>> handlers = new ConcurrentHashMap<>();
    private volatile boolean connected;

    public MqttBus(String clientId, String host, int port) {
        this.client = Mqtt5Client.builder()
                .identifier(clientId)
                .serverHost(host)
                .serverPort(port)
                .automaticReconnectWithDefaultConfig()
                .addConnectedListener(ctx -> subscribeAll())
                .addDisconnectedListener(ctx -> LOG.log(System.Logger.Level.WARNING, "MQTT disconnected: {0}", ctx.getCause().toString()))
                .buildAsync();
        // One dispatcher for every subscription, so re-subscribing never stacks duplicate callbacks.
        client.publishes(MqttGlobalPublishFilter.ALL, publish -> {
            BiConsumer<String, String> handler = handlers.get(publish.getTopic().toString());
            if (handler != null) {
                handler.accept(publish.getTopic().toString(), new String(publish.getPayloadAsBytes(), StandardCharsets.UTF_8));
            }
        });
    }

    /** Registers a handler for an exact topic. The handler runs on the client thread and must not throw. */
    public void subscribe(String topic, BiConsumer<String, String> handler) {
        if (connected) throw new IllegalStateException("subscribe() must be called before connect()");
        handlers.put(topic, handler);
    }

    /** Blocks until the first connection is up; later drops are retried automatically. */
    public void connect() {
        client.connectWith().cleanStart(true).send().join();
        connected = true;
        LOG.log(System.Logger.Level.INFO, "MQTT connected");
    }

    public void publish(String topic, String payload) {
        client.publishWith()
                .topic(topic)
                .qos(MqttQos.AT_LEAST_ONCE)
                .payload(payload.getBytes(StandardCharsets.UTF_8))
                .send()
                .whenComplete((ack, error) -> {
                    if (error != null) {
                        LOG.log(System.Logger.Level.ERROR, "Publish to " + topic + " failed", error);
                    }
                });
    }

    private void subscribeAll() {
        for (String topic : handlers.keySet()) {
            client.subscribeWith().topicFilter(topic).qos(MqttQos.AT_LEAST_ONCE).send()
                    .whenComplete((ack, error) -> {
                        if (error != null) {
                            LOG.log(System.Logger.Level.ERROR, "Subscribe to " + topic + " failed", error);
                        }
                    });
        }
    }

    @Override
    public void close() {
        client.disconnect().join();
    }
}
