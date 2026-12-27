package io.github.akarshanreal.shawty.controllers;

import io.github.akarshanreal.shawty.dtos.ApiError;
import io.github.akarshanreal.shawty.exceptions.InvalidCredentialsException;
import io.github.akarshanreal.shawty.exceptions.InvalidRequestException;
import io.github.akarshanreal.shawty.exceptions.InvalidUrlException;
import io.github.akarshanreal.shawty.exceptions.LinkExpiredException;
import io.github.akarshanreal.shawty.exceptions.LinkNotFoundException;
import io.github.akarshanreal.shawty.exceptions.LogFileNotFoundException;
import io.github.akarshanreal.shawty.exceptions.RateLimitExceededException;
import io.github.akarshanreal.shawty.exceptions.ServiceUnavailableException;
import io.github.akarshanreal.shawty.exceptions.UserAlreadyExistsException;
import io.github.akarshanreal.shawty.exceptions.UserNotFoundException;
import io.github.akarshanreal.shawty.services.RateLimitService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleUserAlreadyExists(UserAlreadyExistsException ex) {
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> handleInvalidCredentials(InvalidCredentialsException ex) {
        return error(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiError> handleUserNotFound(UserNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(LinkNotFoundException.class)
    public ResponseEntity<ApiError> handleLinkNotFound(LinkNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(LogFileNotFoundException.class)
    public ResponseEntity<ApiError> handleLogFileNotFound(LogFileNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(LinkExpiredException.class)
    public ResponseEntity<ApiError> handleLinkExpired(LinkExpiredException ex) {
        return error(HttpStatus.GONE, ex.getMessage());
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiError> handleRateLimitExceeded(RateLimitExceededException ex) {
        ApiError body = new ApiError(
                Instant.now(),
                HttpStatus.TOO_MANY_REQUESTS.value(),
                HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                ex.getMessage()
        );
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(RateLimitService.HEADER_RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .header(RateLimitService.HEADER_LIMIT, String.valueOf(ex.getLimit()))
                .header(RateLimitService.HEADER_REMAINING, String.valueOf(ex.getRemaining()))
                .header(RateLimitService.HEADER_RESET, String.valueOf(ex.getResetEpochSeconds()))
                .body(body);
    }

    @ExceptionHandler({InvalidUrlException.class, InvalidRequestException.class})
    public ResponseEntity<ApiError> handleInvalidInput(RuntimeException ex) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(JwtException.class)
    public ResponseEntity<ApiError> handleJwt(JwtException ex) {
        return error(HttpStatus.UNAUTHORIZED, "Invalid or expired token.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .collect(Collectors.joining("; "));

        return error(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiError> handleBadRequest(Exception ex) {
        return error(HttpStatus.BAD_REQUEST, "Malformed request.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(NoResourceFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not found.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed.");
    }

    @ExceptionHandler(AsyncRequestTimeoutException.class)
    public ResponseEntity<ApiError> handleAsyncTimeout(AsyncRequestTimeoutException ex) {
        log.warn("event=async_request_timeout");
        return error(HttpStatus.SERVICE_UNAVAILABLE, "Request timed out.");
    }

    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<ApiError> handleServiceUnavailable(ServiceUnavailableException ex) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler(CompletionException.class)
    public ResponseEntity<ApiError> handleAsyncFailure(CompletionException ex) {
        Throwable cause = ex;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof UserAlreadyExistsException e) {
            return handleUserAlreadyExists(e);
        }
        if (cause instanceof InvalidCredentialsException e) {
            return handleInvalidCredentials(e);
        }
        if (cause instanceof UserNotFoundException e) {
            return handleUserNotFound(e);
        }
        if (cause instanceof LinkNotFoundException e) {
            return handleLinkNotFound(e);
        }
        if (cause instanceof LinkExpiredException e) {
            return handleLinkExpired(e);
        }
        if (cause instanceof InvalidUrlException || cause instanceof InvalidRequestException) {
            return handleInvalidInput((RuntimeException) cause);
        }
        if (cause instanceof RateLimitExceededException e) {
            return handleRateLimitExceeded(e);
        }
        if (cause instanceof AsyncRequestTimeoutException e) {
            return handleAsyncTimeout(e);
        }
        if (cause instanceof ServiceUnavailableException e) {
            return handleServiceUnavailable(e);
        }
        log.error("event=async_request_failed error={}", cause.getClass().getSimpleName(), cause);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex) {
        log.error("event=unhandled_error error={}", ex.getClass().getSimpleName(), ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error.");
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message) {
        ApiError body = new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message);
        return ResponseEntity.status(status).body(body);
    }
}
