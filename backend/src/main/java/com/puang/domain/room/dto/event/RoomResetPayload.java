package com.puang.domain.room.dto.event;

/** Payload of ROOM_RESET. The room after it went back to the waiting room (same shape as SNAPSHOT). */
public record RoomResetPayload(RoomSnapshotPayload state) {}
