package com.puang.global.sse;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Keeps the open SSE connections of every room and sends events to them.
 *
 * <ul>
 *   <li>One connection per user per room. A new connection closes the old one.</li>
 *   <li>All sending happens on one "sse-sender" thread, so game logic (WorldWorker)
 *       never waits on the network, and events of a room keep their order.</li>
 *   <li>A comment line is sent every 15 seconds so proxies and the app's read timeout
 *       do not close an idle connection.</li>
 *   <li>A connection that fails to receive an event is removed right away.</li>
 *   <li>When a user's connection ends by itself (app closed, network lost, failed send),
 *       every {@link DisconnectListener} is told. Not when a newer connection replaced it,
 *       nor after {@link #disconnect} or {@link #closeRoom}.</li>
 * </ul>
 */
@Slf4j
@Component
public class SseHub {

    static final long TIMEOUT_MILLIS = TimeUnit.MINUTES.toMillis(60);
    static final long HEARTBEAT_SECONDS = 15;

    /** roomCode -> (userId -> emitter) */
    private final Map<String, Map<Long, SseEmitter>> rooms = new ConcurrentHashMap<>();

    /** roomCode -> last event id. Ids grow by one per event inside a room. */
    private final Map<String, AtomicLong> eventIds = new ConcurrentHashMap<>();

    /** Told when a user's connection to a room ends by itself. */
    @FunctionalInterface
    public interface DisconnectListener {
        void onDisconnected(String roomCode, Long userId);
    }

    private final List<DisconnectListener> disconnectListeners = new CopyOnWriteArrayList<>();

    private final ScheduledExecutorService sender = Executors.newSingleThreadScheduledExecutor(
            r -> new Thread(r, "sse-sender")
    );

    public SseHub() {
        sender.scheduleAtFixedRate(this::sendHeartbeat, HEARTBEAT_SECONDS, HEARTBEAT_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * Opens a connection for a user in a room and sends {@code firstEvent} to it only.
     * Callers should pass a {@link GameEventType#SNAPSHOT} event so the app can (re)draw the whole room.
     */
    public SseEmitter subscribe(String roomCode, Long userId, GameEvent firstEvent) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MILLIS);
        Map<Long, SseEmitter> members = rooms.computeIfAbsent(roomCode, k -> new ConcurrentHashMap<>());

        SseEmitter old = members.put(userId, emitter);
        if (old != null) {
            old.complete();
        }

        Runnable cleanup = () -> remove(roomCode, userId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());

        sender.execute(() -> send(roomCode, userId, emitter, firstEvent));
        return emitter;
    }

    public void addDisconnectListener(DisconnectListener listener) {
        disconnectListeners.add(listener);
    }

    /** Sends an event to everyone connected to the room. */
    public void sendToRoom(GameEvent event) {
        sender.execute(() -> {
            Map<Long, SseEmitter> members = rooms.get(event.roomCode());
            if (members == null) {
                return;
            }
            members.forEach((userId, emitter) -> send(event.roomCode(), userId, emitter, event));
        });
    }

    /** Sends an event to one user in the room, if connected. */
    public void sendToUser(Long userId, GameEvent event) {
        sender.execute(() -> {
            Map<Long, SseEmitter> members = rooms.get(event.roomCode());
            SseEmitter emitter = (members == null) ? null : members.get(userId);
            if (emitter != null) {
                send(event.roomCode(), userId, emitter, event);
            }
        });
    }

    /** Closes one user's connection, e.g. when they leave the room. */
    public void disconnect(String roomCode, Long userId) {
        sender.execute(() -> {
            Map<Long, SseEmitter> members = rooms.get(roomCode);
            SseEmitter emitter = (members == null) ? null : members.remove(userId);
            if (emitter != null) {
                emitter.complete();
            }
        });
    }

    /**
     * Closes every connection of the room, e.g. after GAME_ENDED or when the room is deleted.
     * Runs after the events queued before it, so a final event still reaches the app.
     */
    public void closeRoom(String roomCode) {
        sender.execute(() -> {
            Map<Long, SseEmitter> members = rooms.remove(roomCode);
            eventIds.remove(roomCode);
            if (members != null) {
                members.values().forEach(SseEmitter::complete);
            }
        });
    }

    /** Whether the user has an open connection to the room right now. */
    public boolean isConnected(String roomCode, Long userId) {
        Map<Long, SseEmitter> members = rooms.get(roomCode);
        return members != null && members.containsKey(userId);
    }

    /** Number of open connections in a room. */
    public int connectionCount(String roomCode) {
        Map<Long, SseEmitter> members = rooms.get(roomCode);
        return (members == null) ? 0 : members.size();
    }

    private void send(String roomCode, Long userId, SseEmitter emitter, GameEvent event) {
        long id = eventIds.computeIfAbsent(roomCode, k -> new AtomicLong()).incrementAndGet();
        try {
            emitter.send(SseEmitter.event()
                    .id(String.valueOf(id))
                    .name(event.type().name())
                    .data(event, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            log.debug("SSE send failed (room={}, user={}): {}", roomCode, userId, e.getMessage());
            remove(roomCode, userId, emitter);
        }
    }

    private void sendHeartbeat() {
        rooms.forEach((roomCode, members) -> members.forEach((userId, emitter) -> {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException e) {
                remove(roomCode, userId, emitter);
            }
        }));
    }

    /**
     * Forgets the emitter only if it is still the current one, so a newer connection is kept.
     * Does not complete it: this runs from the emitter's own callbacks or after a failed send.
     */
    private void remove(String roomCode, Long userId, SseEmitter emitter) {
        Map<Long, SseEmitter> members = rooms.get(roomCode);
        if (members != null && members.remove(userId, emitter)) {
            notifyDisconnected(roomCode, userId);
        }
    }

    private void notifyDisconnected(String roomCode, Long userId) {
        for (DisconnectListener listener : disconnectListeners) {
            try {
                listener.onDisconnected(roomCode, userId);
            } catch (RuntimeException e) {
                log.warn("Disconnect listener failed (room={}, user={})", roomCode, userId, e);
            }
        }
    }

    @PreDestroy
    void shutdown() {
        sender.shutdownNow();
        rooms.values().forEach(members -> members.values().forEach(SseEmitter::complete));
        rooms.clear();
    }
}
