package com.puang.domain.player.dto;

import com.puang.domain.room.model.Direction;
import jakarta.validation.constraints.NotNull;

/** Body of a move request: which way to slide (UP, DOWN, LEFT, RIGHT). */
public record MoveRequest(@NotNull Direction direction) {}
