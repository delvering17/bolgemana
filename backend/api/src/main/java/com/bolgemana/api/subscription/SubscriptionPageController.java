package com.bolgemana.api.subscription;

import com.bolgemana.domain.SubscriberStatus;
import com.bolgemana.domain.ToolRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;

import static com.bolgemana.api.subscription.SubscriptionResponses.tokenPage;

@Controller
@RequestMapping("/api/subscriptions")
class SubscriptionPageController {

    private final SubscriptionService subscriptions;
    private final SubscriptionVerification verification;
    private final ToolRepository tools;

    SubscriptionPageController(SubscriptionService subscriptions, SubscriptionVerification verification,
                               ToolRepository tools) {
        this.subscriptions = subscriptions;
        this.verification = verification;
        this.tools = tools;
    }

    @GetMapping(value = "/verify", produces = MediaType.TEXT_HTML_VALUE)
    ModelAndView showVerification(@RequestParam("token") String token, HttpServletResponse response) {
        return confirmationForm("subscription-verify", token, response);
    }

    @PostMapping(value = "/verify", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ModelAndView verify(@RequestParam("token") String token, HttpServletResponse response) {
        verification.verify(token);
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
            if (exception.error() != SubscriptionError.INVALID_TOOL_SELECTION) {
                throw exception;
            }
            ModelAndView page = showSettings(token, response).addObject("error", exception.getMessage());
            page.setStatus(exception.error().status());
            return page;
        }
        return showSettings(token, response).addObject("saved", true);
    }

    @GetMapping(value = "/unsubscribe", produces = MediaType.TEXT_HTML_VALUE)
    ModelAndView showUnsubscribe(@RequestParam("token") String token, HttpServletResponse response) {
        return confirmationForm("subscription-unsubscribe", token, response);
    }

    @PostMapping(value = "/unsubscribe", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    ModelAndView unsubscribe(@RequestParam("token") String token, HttpServletResponse response) {
        subscriptions.unsubscribe(token);
        return tokenPage("subscription-unsubscribed", response);
    }

    private static ModelAndView confirmationForm(String view, String token, HttpServletResponse response) {
        return tokenPage(view, response).addObject("token", SubscriptionTokens.requireValid(token));
    }
}
