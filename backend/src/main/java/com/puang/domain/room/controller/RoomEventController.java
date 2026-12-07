package com.puang.domain.room.controller;

import com.puang.domain.room.service.RoomEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/rooms")
public class RoomEventController {

    private final RoomEventService roomEventService;

    /**
     * Server-sent events of a room. The first event is always SNAPSHOT.
     * Not wrapped in ApiResponse because the body is a text/event-stream.
     * Errors before the stream opens (401, 403, 404) are normal ApiResponse JSON.
     */
    @GetMapping(value = "/{code}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> subscribe(
            @PathVariable String code,
            @AuthenticationPrincipal Long userId
    ) {
        SseEmitter emitter = roomEventService.subscribe(code, userId);
        return ResponseEntity.ok()
                // Stops nginx from buffering the stream, so no proxy config change is needed.
                .header("X-Accel-Buffering", "no")
                .header("Cache-Control", "no-cache")
                .body(emitter);
    }
}
