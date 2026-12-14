package com.puang.domain.room.dto;

import com.puang.domain.room.model.GameRoom.RoomSettings;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Body of POST /api/rooms and PATCH /api/rooms/{code}/settings.
 * Both fields are optional: a missing field keeps the current (or default) value.
 */
public record RoomSettingsRequest(
        @Min(RoomSettings.MIN_PLAYERS_LIMIT) @Max(RoomSettings.MAX_PLAYERS_LIMIT) Integer maxPlayers,
        @Min(RoomSettings.MIN_ROUND_TIME) @Max(RoomSettings.MAX_ROUND_TIME) Integer roundTimeSeconds,
        String mapId
) {

    public RoomSettingsRequest(Integer maxPlayers, Integer roundTimeSeconds) {
        this(maxPlayers, roundTimeSeconds, null);
    }

    /** Fills missing fields from {@code base}. */
    public RoomSettings applyTo(RoomSettings base) {
        return new RoomSettings(
                maxPlayers != null ? maxPlayers : base.maxPlayers(),
                roundTimeSeconds != null ? roundTimeSeconds : base.roundTimeSeconds(),
                mapId != null ? mapId : base.mapId()
        );
    }
}
