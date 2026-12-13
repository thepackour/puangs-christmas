package com.puang.domain.room.model;

/**
 * Waiting-room info of one member. {@code colorIndex} is 0 to {@link Lobby#SLOT_COUNT} - 1.
 * {@code connected} is false while the member's app has no SSE connection to the room
 * (e.g. the app was closed). The member stays in the room either way.
 */
public record RoomMember(Long userId, String nickname, int colorIndex, boolean ready, boolean connected) {
    public RoomMember withReady(boolean ready) {
        return new RoomMember(userId, nickname, colorIndex, ready, connected);
    }

    public RoomMember withConnected(boolean connected) {
        return new RoomMember(userId, nickname, colorIndex, ready, connected);
    }
}
