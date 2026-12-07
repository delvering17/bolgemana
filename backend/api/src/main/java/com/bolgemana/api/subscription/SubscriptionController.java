package com.bolgemana.api.subscription;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;

@RestController
@RequestMapping("/api/subscriptions")
class SubscriptionController {

    private final SubscriptionService service;

    SubscriptionController(SubscriptionService service) {
        this.service = service;
    }

    @PostMapping
    ResponseEntity<Void> subscribe(@Valid @RequestBody SubscribeRequest request) {
        service.subscribe(request.email(), request.toolIds());
        return ResponseEntity.accepted().build();
    }

    @GetMapping(value = "/verify", produces = MediaType.TEXT_HTML_VALUE)
    ModelAndView showVerificationForm(@RequestParam("token") String token, HttpServletResponse response) {
        return tokenPage("subscription-verify", response).addObject("token", token);
    }

    @PostMapping(value = "/verify", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ModelAndView verifyFromForm(@RequestParam("token") String token, HttpServletResponse response) {
        service.verify(token);
        return tokenPage("subscription-verified", response);
    }

    @PostMapping("/verify")
    ResponseEntity<Void> verify(@RequestParam("token") String token) {
        service.verify(token);
        return ResponseEntity.noContent().header(HttpHeaders.CACHE_CONTROL, "no-store").build();
    }

    @GetMapping("/manage")
    ResponseEntity<SubscriptionService.SubscriptionSettings> findSettings(@RequestParam("token") String token) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store").body(service.findSettings(token));
    }

    @PutMapping("/manage")
    ResponseEntity<Void> changeSelection(@RequestParam("token") String token, @Valid @RequestBody ToolSelection request) {
        service.changeSelection(token, request.toolIds());
        return ResponseEntity.noContent().header(HttpHeaders.CACHE_CONTROL, "no-store").build();
    }

    @GetMapping(value = "/unsubscribe", produces = MediaType.TEXT_HTML_VALUE)
    ModelAndView showUnsubscribeForm(@RequestParam("token") String token, HttpServletResponse response) {
        return tokenPage("subscription-unsubscribe", response).addObject("token", token);
    }

    @PostMapping(value = "/unsubscribe", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ModelAndView unsubscribeFromForm(@RequestParam("token") String token, HttpServletResponse response) {
        service.unsubscribe(token);
        return tokenPage("subscription-unsubscribed", response);
    }

    @PostMapping("/unsubscribe")
    ResponseEntity<Void> unsubscribe(@RequestParam("token") String token) {
        service.unsubscribe(token);
        return ResponseEntity.noContent().header(HttpHeaders.CACHE_CONTROL, "no-store").build();
    }

    private static ModelAndView tokenPage(String view, HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        return new ModelAndView(view);
    }

    record SubscribeRequest(@NotBlank @Email @Size(max = 255) String email,
                            @NotEmpty List<@NotNull @Positive Long> toolIds) {
    }

    record ToolSelection(@NotEmpty List<@NotNull @Positive Long> toolIds) {
    }
}
