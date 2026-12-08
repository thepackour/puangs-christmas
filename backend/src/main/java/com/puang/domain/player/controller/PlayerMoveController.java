package com.puang.domain.player.controller;

import com.puang.domain.player.dto.MoveRequest;
import com.puang.domain.player.dto.MoveResponse;
import com.puang.domain.player.service.MoveSseBroadcaster;
import com.puang.domain.player.service.PlayerMoveService;
import com.puang.global.response.ApiResponse;
import com.puang.global.response.code.GeneralSuccessCode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/players")
@RequiredArgsConstructor
public class PlayerMoveController {

    private final PlayerMoveService playerMoveService;
    private final MoveSseBroadcaster sseBroadcaster;

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribeEvents() {
        return sseBroadcaster.subscribe();
    }

    @PostMapping("/move")
    public ApiResponse<MoveResponse> move(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody MoveRequest request
    ) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, playerMoveService.move(userId, request));
    }
}
