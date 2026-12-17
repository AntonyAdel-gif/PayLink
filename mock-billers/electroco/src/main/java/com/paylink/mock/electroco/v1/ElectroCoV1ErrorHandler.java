package com.paylink.mock.electroco.v1;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.paylink.mock.electroco.ElectroCoException;

/** v1 error format: {"errorCode":"METER_NOT_FOUND","message":"..."}. */
@RestControllerAdvice(assignableTypes = ElectroCoV1Controller.class)
public class ElectroCoV1ErrorHandler {

    @ExceptionHandler(ElectroCoException.class)
    public ResponseEntity<ErrorResponse> handle(ElectroCoException ex) {
        return ResponseEntity.status(ex.getError().httpStatus())
                .body(new ErrorResponse(ex.getError().v1Code(), ex.getMessage()));
    }

    /** v1 error body. */
    public record ErrorResponse(String errorCode, String message) {
    }
}
