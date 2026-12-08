package com.puang.domain.room.dto.event;

/** Payload of GAME_STARTED. Carries the starting state so the app does not need another request. */
public record GameStartedPayload(RoomSnapshotPayload state) {}
