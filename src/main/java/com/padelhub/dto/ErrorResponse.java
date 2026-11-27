package com.padelhub.dto;

import java.time.LocalDateTime;

/**
 * The JSON body of every error the API returns, so clients always get the same shape.
 */
public record ErrorResponse(LocalDateTime timestamp, int status, String error, String message, String path) {
}
