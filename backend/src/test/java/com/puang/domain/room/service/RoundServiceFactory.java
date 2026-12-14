package com.puang.domain.room.service;

import com.puang.domain.room.repository.RoomRepository;
import com.puang.global.sse.SseHub;
import java.time.Clock;
import java.util.concurrent.ScheduledExecutorService;

/** Lets tests in other packages build a RoundService with their own clock and timer. */
public final class RoundServiceFactory {

    private RoundServiceFactory() {}

    public static RoundService create(RoomRepository roomRepository, SseHub sseHub, Clock clock,
                                      ScheduledExecutorService timer) {
        return new RoundService(roomRepository, sseHub, clock, timer);
    }
}
