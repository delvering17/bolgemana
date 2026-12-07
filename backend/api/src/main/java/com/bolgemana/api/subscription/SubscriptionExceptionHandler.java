package com.bolgemana.api.subscription;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class SubscriptionExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(SubscriptionException.class)
    ResponseEntity<ProblemDetail> handleSubscriptionError(SubscriptionException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(exception.status(), exception.getMessage());
        problem.setProperty("code", exception.getErrorCode());
        return ResponseEntity.status(exception.status())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(problem);
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers,
                                                           HttpStatusCode status, WebRequest request) {
        HttpHeaders responseHeaders = new HttpHeaders(headers);
        responseHeaders.setCacheControl("no-store");
        return super.createResponseEntity(body, responseHeaders, status, request);
    }
}
