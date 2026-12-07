package com.bolgemana.api.subscription;

import org.springframework.http.HttpStatus;

enum SubscriptionError {

    SUBSCRIPTION_CONFLICT(HttpStatus.CONFLICT, "구독 신청이 동시에 처리됐어요. 다시 시도해 주세요."),
    VERIFICATION_EMAIL_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "인증 메일을 보내지 못했어요. 다시 구독을 신청해 주세요."),
    ALREADY_SUBSCRIBED(HttpStatus.CONFLICT, "이미 구독 중인 이메일이에요."),
    INVALID_VERIFICATION_TOKEN(HttpStatus.BAD_REQUEST, "유효하지 않거나 이미 사용한 인증 링크예요."),
    EXPIRED_VERIFICATION_TOKEN(HttpStatus.GONE, "인증 링크가 만료됐어요. 다시 구독을 신청해 주세요."),
    SUBSCRIPTION_INACTIVE(HttpStatus.CONFLICT, "수신거부한 주소예요. 다시 구독을 신청해 주세요."),
    INVALID_TOOL_SELECTION(HttpStatus.BAD_REQUEST, "구독 가능한 툴을 한 개 이상 선택해 주세요."),
    VERIFICATION_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금은 인증 메일을 발급할 수 없어요."),
    INVALID_TOKEN(HttpStatus.BAD_REQUEST, "링크의 토큰이 올바르지 않아요."),
    INVALID_MANAGE_TOKEN(HttpStatus.NOT_FOUND, "유효하지 않은 구독 관리 링크예요.");

    private final HttpStatus status;
    private final String message;

    SubscriptionError(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    HttpStatus status() {
        return status;
    }

    String message() {
        return message;
    }
}
