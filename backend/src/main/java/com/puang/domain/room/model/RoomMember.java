package com.puang.domain.room.model;

/** Waiting-room info of one member. {@code colorIndex} is 0 to {@link Lobby#SLOT_COUNT} - 1. */
public record RoomMember(Long userId, String nickname, int colorIndex, boolean ready) {
    public RoomMember withReady(boolean ready) {
        return new RoomMember(userId, nickname, colorIndex, ready);
    }
}
