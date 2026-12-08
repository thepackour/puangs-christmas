package com.puang.domain.room.dto.event;

import java.util.List;

/**
 * Payload of ROUND_ENDED.
 *
 * @param notMoved users who did not move before the deadline
 */
public record RoundEndedPayload(List<Long> notMoved) {}
