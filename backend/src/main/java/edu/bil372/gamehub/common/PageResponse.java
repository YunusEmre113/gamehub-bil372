package edu.bil372.gamehub.common;

import java.util.List;

/** Shared list envelope: {items, page, size, totalItems}. */
public record PageResponse<T>(List<T> items, int page, int size, long totalItems) {}
