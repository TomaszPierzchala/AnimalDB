package cz.animalhouse.controller;

import cz.animalhouse.exception.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestControllerAdvice
public class RestExceptionHandler {
    public static String extractFirstErrorLine(String text) {
        Matcher matcher = Pattern.compile("ERROR:[^\\n.]*\\.?").matcher(text);
        return matcher.find() ? matcher.group() : null;
    }

    @ExceptionHandler(DuplicateGeneSymbolException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleDuplicateGeneSymbol(DuplicateGeneSymbolException ex) {
        return new ErrorResponse(ex.getMessage());
    }

    @ExceptionHandler(DuplicateStrainCodeException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleDuplicateStrainCode(DuplicateStrainCodeException ex) {
        return new ErrorResponse(ex.getMessage());
    }

    @ExceptionHandler(DuplicateStrainTransgenicLineException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleDuplicateStrainTransgenicLine(DuplicateStrainTransgenicLineException ex) {
        return new ErrorResponse(ex.getMessage());
    }
    
    @ExceptionHandler(TransgenicLineGeneNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleTransgenicLineGeneNotFoundException(TransgenicLineGeneNotFoundException ex) {
        return new ErrorResponse(ex.getMessage());
    }

    public record ErrorResponse(String message) {
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationException(
            MethodArgumentNotValidException exception) {

        var fieldError = exception.getBindingResult()
                .getFieldErrors()
                .getFirst();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", fieldError.getField() + ": " + fieldError.getDefaultMessage());
        response.put("rejectedValue", fieldError.getRejectedValue());

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<String> handleNotFound(
            NoSuchElementException ex) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(ex.getMessage());
    }

    @ExceptionHandler(DuplicateMouseAnimalNumberException.class)
    public ResponseEntity<String> handleDuplicate(
            DuplicateMouseAnimalNumberException ex) {

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleInvalidArgument(
            IllegalArgumentException ex) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ex.getMessage());
    }

    @ExceptionHandler(MouseInUseException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> handleMouseInUse(
            MouseInUseException ex
    ) {
        return Map.of(
                "message",
                Objects.requireNonNull(ex.getMessage())
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        return new ErrorResponse(extractFirstErrorLine(ex.getMostSpecificCause().getMessage()));
    }
}
