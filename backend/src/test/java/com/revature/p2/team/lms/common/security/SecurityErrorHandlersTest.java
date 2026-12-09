package com.revature.p2.team.lms.common.security;

import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.servlet.HandlerExceptionResolver;

class SecurityErrorHandlersTest {

    private final HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
    private final SecurityErrorHandlers handlers = new SecurityErrorHandlers(resolver);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void authenticationFailureGoesToMvcResolver() {
        BadCredentialsException ex = new BadCredentialsException("nope");
        handlers.commence(request, response, ex);
        verify(resolver).resolveException(same(request), same(response), isNull(), same(ex));
    }

    @Test
    void accessDeniedGoesToMvcResolver() {
        AccessDeniedException ex = new AccessDeniedException("nope");
        handlers.handle(request, response, ex);
        verify(resolver).resolveException(same(request), same(response), isNull(), same(ex));
    }
}
