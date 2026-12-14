package com.puang.domain.room.dto.event;

import java.util.List;

/**
 * Payload of GAME_ENDED, sent once every player still in the room has reached the goal.
 *
 * @param winnerIds the 1st place, as a one-element list (kept for older apps)
 * @param ranking   userIds in the order they reached the goal; index 0 is 1st place
 */
public record GameEndedPayload(List<Long> winnerIds, List<Long> ranking) {

    public static GameEndedPayload of(List<Long> ranking) {
        return new GameEndedPayload(ranking.isEmpty() ? List.of() : List.of(ranking.get(0)), List.copyOf(ranking));
    }
}
