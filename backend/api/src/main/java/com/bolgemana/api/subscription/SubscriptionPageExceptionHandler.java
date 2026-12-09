package com.bolgemana.api.subscription;

import com.bolgemana.notification.SubscriptionUrlProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

import static com.bolgemana.api.subscription.SubscriptionResponses.tokenPage;

@ControllerAdvice(assignableTypes = SubscriptionPageController.class)
@Order(0)
class SubscriptionPageExceptionHandler {

    private final SubscriptionUrlProperties urls;

    SubscriptionPageExceptionHandler(SubscriptionUrlProperties urls) {
        this.urls = urls;
    }

    @ExceptionHandler(SubscriptionException.class)
    ModelAndView subscriptionError(SubscriptionException exception, HttpServletRequest request, HttpServletResponse response) {
        return linkError(exception.error(), request, response);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ModelAndView missingToken(HttpServletRequest request, HttpServletResponse response) {
        return linkError(SubscriptionError.INVALID_TOKEN, request, response);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ModelAndView invalidToolInput(HttpServletResponse response) {
        return errorPage(HttpStatus.BAD_REQUEST, "선택한 도구를 다시 확인해 주세요.", response)
                .addObject("guidance", "이전 화면으로 돌아가 도구를 다시 선택해 주세요.");
    }

    private ModelAndView linkError(SubscriptionError error, HttpServletRequest request, HttpServletResponse response) {
        ModelAndView page = errorPage(error.status(), error.message(), response);
        if (!request.getRequestURI().endsWith("/verify")) {
            return page.addObject("guidance", "가장 최근에 받은 볼게많아 메일에서 링크를 다시 열어 주세요.");
        }
        if (urls.hasFrontend()) {
            return page.addObject("signupUrl", urls.frontendBaseUrl().toString());
        }
        return page.addObject("guidance", "구독 신청 화면에서 인증 메일을 다시 요청해 주세요.");
    }

    private static ModelAndView errorPage(HttpStatus status, String message, HttpServletResponse response) {
        ModelAndView page = tokenPage("subscription-error", response).addObject("message", message);
        page.setStatus(status);
        return page;
    }
}
