package com.bolgemana.api.subscription;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.ModelAndView;

final class SubscriptionResponses {

    static final String NO_STORE = "no-store";

    static final ResponseEntity<Void> TOKEN_ACTION_NO_CONTENT = noStoreResponse(HttpStatus.NO_CONTENT).build();

    private SubscriptionResponses() {
    }

    static ResponseEntity.BodyBuilder noStoreResponse(HttpStatusCode status) {
        return ResponseEntity.status(status).header(HttpHeaders.CACHE_CONTROL, NO_STORE);
    }

    static ModelAndView tokenPage(String view, HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, NO_STORE);
        response.setHeader("Referrer-Policy", "no-referrer");
        return new ModelAndView(view);
    }
}
