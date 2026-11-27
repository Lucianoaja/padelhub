package com.padelhub.exception;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.padelhub.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Turns every exception into the same clean JSON body: timestamp, status, error, message, path.
 * The client never sees a stack trace; unexpected errors are logged here instead.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** All our business rules. Each exception already knows its HTTP status. */
    @ExceptionHandler(PadelClubException.class)
    public ResponseEntity<ErrorResponse> handleBusinessRule(PadelClubException ex, HttpServletRequest request) {
        return build(ex.getStatus(), ex.getMessage(), request);
    }

    /** @Valid failed: list every wrong field, e.g. "email: must be a well-formed email address". */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex,
                                                          HttpServletRequest request) {
        List<String> problems = new ArrayList<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            problems.add(error.getField() + ": " + error.getDefaultMessage());
        }
        Collections.sort(problems); // same order every time, easier to read and to test
        return build(HttpStatus.BAD_REQUEST, "Invalid request: " + String.join("; ", problems), request);
    }

    /** No X-Username header: we don't know who is acting, so 401. */
    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ErrorResponse> handleMissingHeader(MissingRequestHeaderException ex,
                                                             HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, "Missing header '" + ex.getHeaderName()
                + "'. Say which user is acting, for example: reception", request);
    }

    /** A required ?parameter is missing, e.g. GET /api/courts/1/slots without ?date=2026-12-01. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException ex,
                                                                HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "Missing request parameter '" + ex.getParameterName() + "'", request);
    }

    /**
     * The body could not be read. When Jackson (the JSON library) knows which field had a wrong value,
     * e.g. "LATE" for a status, "abc" for a price or "2026-13-01" for a date, the message names that field.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex,
                                                              HttpServletRequest request) {
        if (ex.getCause() instanceof InvalidFormatException wrongValue && !wrongValue.getPath().isEmpty()) {
            String field = wrongValue.getPath().get(0).getFieldName();
            return build(HttpStatus.BAD_REQUEST, "'" + wrongValue.getValue() + "' is not a valid value for '"
                    + field + "'", request);
        }
        return build(HttpStatus.BAD_REQUEST, "Request body is missing, is not valid JSON, "
                + "or has a value of the wrong type (check numbers, dates and allowed values)", request);
    }

    /** A path variable of the wrong type, e.g. /api/members/abc. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                            HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "'" + ex.getValue() + "' is not a valid value for '"
                + ex.getName() + "'", request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleUnknownUrl(NoResourceFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "There is no endpoint at this URL", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleWrongMethod(HttpRequestMethodNotSupportedException ex,
                                                           HttpServletRequest request) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, ex.getMethod() + " is not supported at this URL", request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleWrongContentType(HttpMediaTypeNotSupportedException ex,
                                                                HttpServletRequest request) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Send the body as JSON (Content-Type: application/json)",
                request);
    }

    /** Safety net: the database refused a duplicate or a broken link that a service check did not catch. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDatabaseConflict(DataIntegrityViolationException ex,
                                                                HttpServletRequest request) {
        log.warn("Database refused a change on {}: {}", request.getRequestURI(),
                ex.getMostSpecificCause().getMessage());
        return build(HttpStatus.CONFLICT, "The change conflicts with existing data, for example a duplicate value",
                request);
    }

    /** Anything we did not expect: log the details for us, show a short message to the client. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on our side. Please try again later",
                request);
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String message, HttpServletRequest request) {
        ErrorResponse body = new ErrorResponse(LocalDateTime.now(), status.value(), status.getReasonPhrase(),
                message, request.getRequestURI());
        return ResponseEntity.status(status).body(body);
    }
}
