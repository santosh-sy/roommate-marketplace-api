package com.santosh.roommate_marketplace_api.property.dto;

import java.time.LocalDate;

/** Optional body for approve (move-in date) and end (move-out date). */
public record OccupancyDateRequest(LocalDate date) {
}
