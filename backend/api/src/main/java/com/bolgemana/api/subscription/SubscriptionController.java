package com.bolgemana.api.subscription;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/subscriptions")
class SubscriptionController {

    private final SubscriptionService service;
    private final SubscriptionRegistration registration;

    SubscriptionController(SubscriptionService service, SubscriptionRegistration registration) {
        this.service = service;
        this.registration = registration;
    }

    @PostMapping
    ResponseEntity<Void> subscribe(@Valid @RequestBody SubscribeRequest request) {
        registration.subscribe(request.email(), request.toolIds());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/verify")
    ResponseEntity<Void> verify(@RequestParam("token") String token) {
        registration.verify(token);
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

    @PostMapping("/unsubscribe")
    ResponseEntity<Void> unsubscribe(@RequestParam("token") String token) {
        service.unsubscribe(token);
        return ResponseEntity.noContent().header(HttpHeaders.CACHE_CONTROL, "no-store").build();
    }

    record SubscribeRequest(
            @NotBlank(message = "이메일 주소를 입력해 주세요.")
            @Email(message = "이메일 주소 형식을 확인해 주세요.")
            @Size(max = 255, message = "이메일 주소는 {max}자 이내로 입력해 주세요.") String email,
            @NotEmpty(message = "받아볼 도구를 한 개 이상 선택해 주세요.")
            List<@NotNull(message = "선택한 도구를 다시 확인해 주세요.")
                 @Positive(message = "선택한 도구를 다시 확인해 주세요.") Long> toolIds
    ) {
    }

    record ToolSelection(
            @NotEmpty(message = "받아볼 도구를 한 개 이상 선택해 주세요.")
            List<@NotNull(message = "선택한 도구를 다시 확인해 주세요.")
                 @Positive(message = "선택한 도구를 다시 확인해 주세요.") Long> toolIds
    ) {
    }
}
