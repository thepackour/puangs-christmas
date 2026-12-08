package com.puang.domain.room.dto;

import jakarta.validation.constraints.NotNull;

/** Body of PUT /api/rooms/{code}/ready. */
public record ReadyRequest(@NotNull Boolean ready) {}
