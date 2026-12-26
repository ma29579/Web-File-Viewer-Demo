package de.fileviewer.backend.web;

import de.fileviewer.backend.service.ResourceNotFoundException;
import de.fileviewer.backend.service.UnsupportedMediaFormatException;
import de.fileviewer.backend.storage.InvalidByteRangeException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        detail.setTitle("Ressource nicht gefunden");
        return detail;
    }

    @ExceptionHandler(UnsupportedMediaFormatException.class)
    public ProblemDetail handleUnsupportedFormat(UnsupportedMediaFormatException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        detail.setTitle("Nicht unterstütztes Dateiformat");
        return detail;
    }

    @ExceptionHandler(InvalidByteRangeException.class)
    public ResponseEntity<ProblemDetail> handleInvalidRange(InvalidByteRangeException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE, ex.getMessage());
        detail.setTitle("Angeforderter Byte-Range nicht erfüllbar");
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.CONTENT_RANGE, "bytes */" + ex.getTotalSizeBytes());
        return new ResponseEntity<>(detail, headers, HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Die gesendeten Eingabedaten sind ungültig."
        );
        detail.setTitle("Validierungsfehler");
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        detail.setProperty("errors", fieldErrors);
        return detail;
    }
}
