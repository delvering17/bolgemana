package com.bolgemana.api.subscription;

import com.bolgemana.support.hash.Sha256;

import java.security.SecureRandom;
import java.util.Base64;

final class SubscriptionTokens {

    private static final SecureRandom RANDOM = new SecureRandom();

    private SubscriptionTokens() {
    }

    static String generate() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String requireValid(String token) {
        if (token.isBlank() || token.length() > 64) {
            throw new SubscriptionException(SubscriptionError.INVALID_TOKEN);
        }
        return token;
    }

    static String hash(String token) {
        return Sha256.hexOfUtf8(token);
    }
}
