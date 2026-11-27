package com.cubetech.eventregistration.controller;

import com.cubetech.eventregistration.dto.ApiDtos.ErrorResponse;
import com.cubetech.eventregistration.service.RequestFailure;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(RequestFailure.class)
    ResponseEntity<ErrorResponse> applicationFailure(RequestFailure error) {
        return response(error.status(), error.code(), error.getMessage(), error.fields());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> fieldErrors(MethodArgumentNotValidException error) {
        Map<String, String> fields = new LinkedHashMap<>();
        error.getBindingResult().getFieldErrors().forEach(field ->
            fields.merge(field.getField(), field.getDefaultMessage(), (first, second) ->
                second.startsWith("Enter your") ? second : first));
        return response(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Check the highlighted fields.", fields);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
        HandlerMethodValidationException.class})
    ResponseEntity<ErrorResponse> badRequest(Exception error) {
        return response(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Check your request and try again.", Map.of());
    }

    private static ResponseEntity<ErrorResponse> response(HttpStatus status, String code, String message,
                                                           Map<String, String> fields) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
            .body(new ErrorResponse(code, message, fields));
    }
}
