package com.paylink.mock.electroco.v2;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.paylink.mock.electroco.ElectroCoException;

/** v2 error format: {"error":{"code":"UNKNOWN_METER","detail":"..."}}. */
@RestControllerAdvice(assignableTypes = ElectroCoV2Controller.class)
public class ElectroCoV2ErrorHandler {

    @ExceptionHandler(ElectroCoException.class)
    public ResponseEntity<ErrorResponse> handle(ElectroCoException ex) {
        return ResponseEntity.status(ex.getError().httpStatus())
                .body(new ErrorResponse(new ErrorDetail(ex.getError().v2Code(), ex.getMessage())));
    }

    /** v2 error body. */
    public record ErrorResponse(ErrorDetail error) {
    }

    /** v2 error details. */
    public record ErrorDetail(String code, String detail) {
    }
}
