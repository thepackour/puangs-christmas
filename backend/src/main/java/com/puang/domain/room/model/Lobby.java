package com.puang.domain.room.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;

/**
 * Members of a room: join order, host, color slots and ready state.
 * Not thread-safe: use only while holding {@code synchronized (room)} on the owning {@link GameRoom}.
 */
public class Lobby {

    /**
     * Player slots. A slot gives both the color (colorIndex) and the spawn corner,
     * and a player keeps it until they leave. Also the max players of a room.
     */
    public static final int SLOT_COUNT = 4;

    /** userId -> member, in join order. */
    private final Map<Long, RoomMember> members = new LinkedHashMap<>();
    @Getter
    private Long hostId;

    /**
     * Adds a member in the lowest free slot. The first member becomes the host.
     * A new member counts as connected: their app opens the room stream right after joining.
     */
    public RoomMember join(Long userId, String nickname) {
        RoomMember member = new RoomMember(userId, nickname, nextFreeSlot(), false, true);
        members.put(userId, member);
        if (hostId == null) {
            hostId = userId;
        }
        return member;
    }

    /** Removes a member. If the host left, the member who joined earliest becomes the new host. */
    public void leave(Long userId) {
        members.remove(userId);
        if (userId.equals(hostId)) {
            hostId = members.isEmpty() ? null : members.keySet().iterator().next();
            // The new host does not need to be ready.
            if (hostId != null) {
                setReady(hostId, false);
            }
        }
    }

    public boolean isMember(Long userId) {
        return members.containsKey(userId);
    }

    public boolean isHost(Long userId) {
        return userId != null && userId.equals(hostId);
    }

    public int size() {
        return members.size();
    }

    public boolean isEmpty() {
        return members.isEmpty();
    }

    /** Members in join order (a copy). */
    public List<RoomMember> getMembers() {
        return new ArrayList<>(members.values());
    }

    /** userIds in join order (a copy). */
    public List<Long> getMemberIds() {
        return new ArrayList<>(members.keySet());
    }

    public void setReady(Long userId, boolean ready) {
        members.computeIfPresent(userId, (id, m) -> m.withReady(ready));
    }

    /** Sets whether the member's app is connected. Returns true if it changed. */
    public boolean setConnected(Long userId, boolean connected) {
        RoomMember m = members.get(userId);
        if (m == null || m.connected() == connected) {
            return false;
        }
        members.put(userId, m.withConnected(connected));
        return true;
    }

    public void clearReady() {
        members.replaceAll((id, m) -> m.withReady(false));
    }

    /** True when every member except the host pressed ready. */
    public boolean allGuestsReady() {
        return members.values().stream()
                .filter(m -> !m.userId().equals(hostId))
                .allMatch(RoomMember::ready);
    }

    private int nextFreeSlot() {
        boolean[] used = new boolean[SLOT_COUNT];
        for (RoomMember m : members.values()) {
            if (m.colorIndex() < SLOT_COUNT) {
                used[m.colorIndex()] = true;
            }
        }
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (!used[i]) {
                return i;
            }
        }
        return members.size() % SLOT_COUNT;
    }
}
