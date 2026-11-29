package com.blip.fleetproof.platform.shared.interfaces.rest.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class RequestIdentity {
    private RequestIdentity() {}

    public static Long userId(HttpServletRequest request) {
        return (Long) request.getAttribute(JwtAuthenticationFilter.USER_ID_ATTRIBUTE);
    }

    public static void requireOwner(HttpServletRequest request, Long requestedUserId) {
        if (requestedUserId == null || !userId(request).equals(requestedUserId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "The authenticated user cannot access another user's data");
    }
}
