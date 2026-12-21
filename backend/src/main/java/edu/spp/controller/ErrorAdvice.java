package edu.spp.controller;
import edu.spp.service.ApiException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import java.util.*;

@RestControllerAdvice
public class ErrorAdvice {
    @ExceptionHandler(ApiException.class) public ResponseEntity<?> api(ApiException e) {var body=new LinkedHashMap<String,Object>();body.put("code",e.code);body.put("message",e.getMessage());if(e.details!=null)body.put("details",e.details);return ResponseEntity.status(e.status).body(body);}
    @ExceptionHandler(MethodArgumentNotValidException.class) public ResponseEntity<?> validation(MethodArgumentNotValidException e) {return ResponseEntity.badRequest().body(Map.of("code","VALIDATION","message","Check the submitted fields","details",e.getBindingResult().getFieldErrors().stream().map(f->Map.of("field",f.getField(),"message",Objects.requireNonNullElse(f.getDefaultMessage(),"Invalid"))).toList()));}
    @ExceptionHandler({IllegalArgumentException.class,org.springframework.http.converter.HttpMessageNotReadableException.class}) public ResponseEntity<?> invalid(Exception e) {return ResponseEntity.badRequest().body(Map.of("code","VALIDATION","message","Invalid request values"));}
    @ExceptionHandler(DataAccessException.class) public ResponseEntity<?> database(DataAccessException e) {return ResponseEntity.status(409).body(Map.of("code","DATA_CONFLICT","message","This change conflicts with an existing record, finalized offering, or data rule"));}
    @ExceptionHandler(MaxUploadSizeExceededException.class) public ResponseEntity<?> size(Exception e) {return ResponseEntity.status(413).body(Map.of("code","FILE_TOO_LARGE","message","CSV files must be at most 2 MB"));}
    @ExceptionHandler({jakarta.validation.ConstraintViolationException.class,org.springframework.web.method.annotation.HandlerMethodValidationException.class}) public ResponseEntity<?> methodValidation(Exception e) {return ResponseEntity.badRequest().body(Map.of("code","VALIDATION","message","Check the submitted fields and row values"));}
    @ExceptionHandler(Exception.class) public ResponseEntity<?> unexpected(Exception e) {return ResponseEntity.internalServerError().body(Map.of("code","INTERNAL_ERROR","message","The request could not be completed"));}
}
