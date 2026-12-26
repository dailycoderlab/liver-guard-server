package com.sky.liverguard.model.dto;

public record LoginPollResponse(
        String status,
        String token,
        UserProfile user
) {
    public static LoginPollResponse pending() {
        return new LoginPollResponse("PENDING", null, null);
    }

    public static LoginPollResponse success(String token, UserProfile user) {
        return new LoginPollResponse("SUCCESS", token, user);
    }

    public static LoginPollResponse expired() {
        return new LoginPollResponse("EXPIRED", null, null);
    }
}
