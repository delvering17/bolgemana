package com.bolgemana.api.subscription;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestControllerAdvice
class SubscriptionExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(SubscriptionException.class)
    ResponseEntity<ProblemDetail> handleSubscriptionError(SubscriptionException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(exception.status(), exception.getMessage());
        problem.setProperty("code", exception.getErrorCode());
        if (SubscriptionError.INVALID_TOOL_SELECTION.name().equals(exception.getErrorCode())) {
            problem.setProperty("fieldErrors", Map.of("toolIds", exception.getMessage()));
        }
        return ResponseEntity.status(exception.status())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(problem);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
                                                                   HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "입력 항목을 확인해 주세요.");
        problem.setProperty("code", "VALIDATION_FAILED");
        problem.setProperty("fieldErrors", firstMessageByFormField(exception.getBindingResult().getFieldErrors()));
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    private static Map<String, String> firstMessageByFormField(List<FieldError> errors) {
        Map<String, String> messages = new LinkedHashMap<>();
        for (FieldError error : errors) {
            String field = error.getField();
            int index = field.indexOf('[');
            String message = error.getDefaultMessage();
            if (message != null) {
                messages.putIfAbsent(index < 0 ? field : field.substring(0, index), message);
            }
        }
        return messages;
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException exception,
                                                                  HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, "요청 형식을 확인해 주세요.");
        problem.setProperty("code", "INVALID_REQUEST_BODY");
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException exception,
                                                                          HttpHeaders headers, HttpStatusCode status,
                                                                          WebRequest request) {
        if (!"token".equals(exception.getParameterName())) {
            return super.handleMissingServletRequestParameter(exception, headers, status, request);
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, SubscriptionError.INVALID_TOKEN.message());
        problem.setProperty("code", SubscriptionError.INVALID_TOKEN.name());
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers,
                                                           HttpStatusCode status, WebRequest request) {
        HttpHeaders responseHeaders = new HttpHeaders(headers);
        responseHeaders.setCacheControl("no-store");
        return super.createResponseEntity(body, responseHeaders, status, request);
    }
}
