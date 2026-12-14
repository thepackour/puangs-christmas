package com.puang.domain.room.dto.event;

/** Payload of ROOM_SETTINGS_CHANGED. {@code mapName} is the English map name shown in the app. */
public record RoomSettingsChangedPayload(int maxPlayers, int roundTimeSeconds, String mapId, String mapName) {}
