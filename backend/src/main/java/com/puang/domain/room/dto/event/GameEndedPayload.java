package com.puang.domain.room.dto.event;

import java.util.List;

/** Payload of GAME_ENDED. A list because the rule for a tie in the same round is not decided yet. */
public record GameEndedPayload(List<Long> winnerIds) {}
