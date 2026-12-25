package com.admitflow.auth;

import com.admitflow.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final CsrfTokenRepository csrfTokenRepository;

    public AuthController(
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            CsrfTokenRepository csrfTokenRepository) {

        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    @GetMapping("/csrf")
    public ApiResponse<String> csrf(HttpServletRequest request) {

        CsrfToken csrfToken = (CsrfToken) request.getAttribute(
                CsrfToken.class.getName()
        );

        if (csrfToken == null) {
            throw new IllegalStateException("CSRF token is unavailable");
        }

        return ApiResponse.success(
                "CSRF token generated",
                csrfToken.getToken()
        );
    }

    @PostMapping("/login")
    public ApiResponse<String> login(
            @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        if (request == null
                || request.institutionCode() == null
                || request.email() == null
                || request.password() == null
                || request.institutionCode().isBlank()
                || request.email().isBlank()
                || request.password().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Institution code, email and password are required"
            );
        }

        String login = request.institutionCode().trim()
                + "|"
                + request.email().trim().toLowerCase(Locale.ROOT);

        Authentication authentication =
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                login,
                                request.password()
                        )
                );

        // Rotate the existing session ID after successful authentication.
        if (httpRequest.getSession(false) != null) {
            httpRequest.changeSessionId();
        }

        // Invalidate the pre-login CSRF token.
        csrfTokenRepository.saveToken(null, httpRequest, httpResponse);

        SecurityContext context =
                SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        // Persist authentication using the configured repository.
        securityContextRepository.saveContext(
                context,
                httpRequest,
                httpResponse
        );

        return ApiResponse.success(
                "Staff login successful",
                "Authenticated"
        );
    }

    public record LoginRequest(
            String institutionCode,
            String email,
            String password
    ) {}
}