package com.syskan.lms.content.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SecurityConfigTest {

    private SecurityConfig securityConfig;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    private ByteArrayOutputStream outputStream;

    @BeforeEach
    void setUp() throws IOException {
        securityConfig = new SecurityConfig();
        outputStream = new ByteArrayOutputStream();

        ServletOutputStream servletOutputStream = new ServletOutputStream() {
            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener writeListener) {
            }

            @Override
            public void write(int b) {
                outputStream.write(b);
            }
        };

        lenient().when(response.getOutputStream()).thenReturn(servletOutputStream);
    }

    // --------------------------------------------------
    // jwtDecoder
    // --------------------------------------------------

    @Test
    void jwtDecoder_shouldBuildDecoderWithIssuerAndJwks() {
        JwtDecoder decoder = securityConfig.jwtDecoder(
                "https://issuer.example", "https://issuer.example/jwks");

        assertNotNull(decoder);
    }

    // --------------------------------------------------
    // unauthenticated handler
    // --------------------------------------------------

    @Test
    void unauthenticated_shouldWrite401WithWwwAuthenticateHeader() throws Exception {
        when(request.getRequestURI()).thenReturn("/api/lessons");

        AuthenticationException ex = new AuthenticationException("no auth") {};

        // unauthenticated is private; invoke via reflection
        invokeHandler("unauthenticated", request, response, ex);

        verify(response).setHeader("WWW-Authenticate", "Bearer");
        verify(response).setStatus(401);
        verify(response).setContentType("application/json");

        String json = outputStream.toString();
        Map<String, Object> body = new ObjectMapper().readValue(json, Map.class);

        assertEquals(401, body.get("status"));
        assertEquals("UNAUTHENTICATED", body.get("code"));
        assertEquals("Authentication is required", body.get("message"));
        assertEquals("/api/lessons", body.get("path"));
    }

    // --------------------------------------------------
    // forbidden handler
    // --------------------------------------------------

    @Test
    void forbidden_shouldWrite403() throws Exception {
        when(request.getRequestURI()).thenReturn("/api/admin");

        AccessDeniedException ex = new AccessDeniedException("denied");

        invokeHandler("forbidden", request, response, ex);

        verify(response).setStatus(403);
        verify(response).setContentType("application/json");

        String json = outputStream.toString();
        Map<String, Object> body = new ObjectMapper().readValue(json, Map.class);

        assertEquals(403, body.get("status"));
        assertEquals("FORBIDDEN", body.get("code"));
        assertEquals("Access denied", body.get("message"));
        assertEquals("/api/admin", body.get("path"));
    }

    // --------------------------------------------------
    // write (indirect coverage via the handlers above,
    // plus a direct call for good measure)
    // --------------------------------------------------

    @Test
    void write_shouldSerializeBodyWithAllFields() throws Exception {
        when(request.getRequestURI()).thenReturn("/test/path");

        invokeWrite(request, response, 418, "TEAPOT", "I'm a teapot");

        verify(response).setStatus(418);
        verify(response).setContentType("application/json");

        String json = outputStream.toString();
        Map<String, Object> body = new ObjectMapper().readValue(json, Map.class);

        assertEquals(418, body.get("status"));
        assertEquals("TEAPOT", body.get("code"));
        assertEquals("I'm a teapot", body.get("message"));
        assertEquals("/test/path", body.get("path"));

        // Verify key order via LinkedHashMap serialization
        assertTrue(json.indexOf("\"status\"") < json.indexOf("\"code\""));
        assertTrue(json.indexOf("\"code\"") < json.indexOf("\"message\""));
        assertTrue(json.indexOf("\"message\"") < json.indexOf("\"path\""));
    }

    // --------------------------------------------------
    // securityFilterChain
    // --------------------------------------------------


    // --------------------------------------------------
    // Reflection helpers to invoke private methods
    // --------------------------------------------------

    private void invokeHandler(String methodName, HttpServletRequest req,
                               HttpServletResponse res, Exception ex) throws Exception {
        var method = SecurityConfig.class.getDeclaredMethod(
                methodName, HttpServletRequest.class, HttpServletResponse.class,
                methodName.equals("unauthenticated")
                        ? AuthenticationException.class
                        : AccessDeniedException.class);
        method.setAccessible(true);
        method.invoke(securityConfig, req, res, ex);
    }

    private void invokeWrite(HttpServletRequest req, HttpServletResponse res,
                             int status, String code, String message) throws Exception {
        var method = SecurityConfig.class.getDeclaredMethod(
                "write", HttpServletRequest.class, HttpServletResponse.class,
                int.class, String.class, String.class);
        method.setAccessible(true);
        method.invoke(securityConfig, req, res, status, code, message);
    }
}