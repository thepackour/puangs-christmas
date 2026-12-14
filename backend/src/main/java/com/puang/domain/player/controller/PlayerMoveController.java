package com.puang.domain.player.controller;

import com.puang.domain.player.dto.BlockMoveResponse;
import com.puang.domain.player.dto.MoveRequest;
import com.puang.domain.player.dto.MoveResponse;
import com.puang.domain.player.service.PlayerMoveService;
import com.puang.global.response.ApiResponse;
import com.puang.global.response.code.GeneralSuccessCode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Moves in a running game. Everyone in the room gets the result over SSE too. */
@RestController
@RequestMapping("/api/rooms/{code}")
@RequiredArgsConstructor
public class PlayerMoveController {

    private final PlayerMoveService playerMoveService;

    /** Slides the caller's character. This is the caller's one action of the round. */
    @PostMapping("/move")
    public ApiResponse<MoveResponse> move(
            @PathVariable String code,
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody MoveRequest request
    ) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK,
                playerMoveService.moveSelf(code, userId, request.direction()));
    }

    /**
     * Slides movable block {@code blockId} (its index in the room). This is the caller's one action
     * of the round, and uses one of their 2 block moves in this game.
     */
    @PostMapping("/blocks/{blockId}/move")
    public ApiResponse<BlockMoveResponse> moveBlock(
            @PathVariable String code,
            @PathVariable int blockId,
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody MoveRequest request
    ) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK,
                playerMoveService.moveBlock(code, userId, blockId, request.direction()));
    }
}
