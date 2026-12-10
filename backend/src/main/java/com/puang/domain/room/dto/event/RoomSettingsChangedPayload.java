package com.puang.domain.room.dto.event;

/** Payload of ROOM_SETTINGS_CHANGED. */
public record RoomSettingsChangedPayload(int maxPlayers, int roundTimeSeconds) {}
