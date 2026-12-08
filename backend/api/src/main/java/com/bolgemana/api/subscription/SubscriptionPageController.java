package com.bolgemana.api.subscription;

import com.bolgemana.domain.SubscriberStatus;
import com.bolgemana.domain.ToolRepository;
import com.bolgemana.notification.SubscriptionUrlProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;

@Controller
@RequestMapping("/api/subscriptions")
class SubscriptionPageController {

    private final SubscriptionService subscriptions;
    private final SubscriptionRegistration registration;
    private final ToolRepository tools;
    private final SubscriptionUrlProperties urls;

    SubscriptionPageController(SubscriptionService subscriptions, SubscriptionRegistration registration,
                               ToolRepository tools, SubscriptionUrlProperties urls) {
        this.subscriptions = subscriptions;
        this.registration = registration;
        this.tools = tools;
        this.urls = urls;
    }

    @GetMapping(value = "/verify", produces = MediaType.TEXT_HTML_VALUE)
    ModelAndView showVerification(@RequestParam("token") String token, HttpServletResponse response) {
        return tokenPage("subscription-verify", response).addObject("token", SubscriptionTokens.requireValid(token));
    }

    @PostMapping(value = "/verify", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ModelAndView verify(@RequestParam("token") String token, HttpServletResponse response) {
        registration.verify(token);
        return tokenPage("subscription-verified", response);
    }

    @GetMapping(value = "/manage-page", produces = MediaType.TEXT_HTML_VALUE)
    ModelAndView showSettings(@RequestParam("token") String token, HttpServletResponse response) {
        SubscriptionService.SubscriptionSettings settings = subscriptions.findSettings(token);
        return tokenPage("subscription-manage", response)
                .addObject("token", token)
                .addObject("settings", settings)
                .addObject("editable", settings.status() != SubscriberStatus.UNSUBSCRIBED)
                .addObject("tools", tools.findAllByActiveIsTrueOrderByIdAsc());
    }

    @PostMapping(value = "/manage-page", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ModelAndView updateSettings(@RequestParam("token") String token,
                                @RequestParam(value = "toolIds", required = false) List<Long> toolIds,
                                HttpServletResponse response) {
        try {
            subscriptions.changeSelection(token, toolIds == null ? List.of() : toolIds);
        } catch (SubscriptionException exception) {
            if (!SubscriptionError.INVALID_TOOL_SELECTION.name().equals(exception.getErrorCode())) {
                throw exception;
            }
            ModelAndView page = showSettings(token, response).addObject("error", exception.getMessage());
            page.setStatus(exception.status());
            return page;
        }
        return showSettings(token, response).addObject("saved", true);
    }

    @GetMapping(value = "/unsubscribe", produces = MediaType.TEXT_HTML_VALUE)
    ModelAndView showUnsubscribe(@RequestParam("token") String token, HttpServletResponse response) {
        return tokenPage("subscription-unsubscribe", response).addObject("token", SubscriptionTokens.requireValid(token));
    }

    @PostMapping(value = "/unsubscribe", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ModelAndView unsubscribe(@RequestParam("token") String token, HttpServletResponse response) {
        subscriptions.unsubscribe(token);
        return tokenPage("subscription-unsubscribed", response);
    }

    @ExceptionHandler(SubscriptionException.class)
    ModelAndView subscriptionError(SubscriptionException exception, HttpServletRequest request, HttpServletResponse response) {
        return linkError(exception.status(), exception.getMessage(), request, response);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ModelAndView missingToken(HttpServletRequest request, HttpServletResponse response) {
        return linkError(HttpStatus.BAD_REQUEST, SubscriptionError.INVALID_TOKEN.message(), request, response);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ModelAndView invalidToolInput(HttpServletResponse response) {
        ModelAndView page = tokenPage("subscription-error", response)
                .addObject("message", "선택한 도구를 다시 확인해 주세요.")
                .addObject("guidance", "이전 화면으로 돌아가 도구를 다시 선택해 주세요.");
        page.setStatus(HttpStatus.BAD_REQUEST);
        return page;
    }

    private ModelAndView linkError(HttpStatus status, String message, HttpServletRequest request, HttpServletResponse response) {
        ModelAndView page = tokenPage("subscription-error", response).addObject("message", message);
        page.setStatus(status);
        if (request.getRequestURI().endsWith("/verify")) {
            if (urls.hasFrontend()) {
                page.addObject("signupUrl", urls.frontendBaseUrl().toString());
            } else {
                page.addObject("guidance", "구독 신청 화면에서 인증 메일을 다시 요청해 주세요.");
            }
        } else {
            page.addObject("guidance", "가장 최근에 받은 볼게많아 메일에서 링크를 다시 열어 주세요.");
        }
        return page;
    }

    private static ModelAndView tokenPage(String view, HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
        return new ModelAndView(view);
    }
}
