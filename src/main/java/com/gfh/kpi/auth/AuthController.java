package com.gfh.kpi.auth;

import com.gfh.kpi.auth.AuthService.AuthTokens;
import com.gfh.kpi.auth.AuthService.LoginOutcome;
import com.gfh.kpi.auth.dto.ChangePasswordRequest;
import com.gfh.kpi.auth.dto.ForgotPasswordRequest;
import com.gfh.kpi.auth.dto.LoginRequest;
import com.gfh.kpi.auth.dto.LoginResponse;
import com.gfh.kpi.auth.dto.PdpaAcceptRequest;
import com.gfh.kpi.auth.dto.ResetPasswordRequest;
import com.gfh.kpi.common.config.AppProperties;
import com.gfh.kpi.common.exception.ApiException;
import com.gfh.kpi.common.exception.ErrorCode;
import com.gfh.kpi.common.security.CookieUtil;
import com.gfh.kpi.common.security.JwtCookieAuthFilter.AuthPrincipal;
import com.gfh.kpi.common.web.ClientRequestInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final CookieUtil cookieUtil;
    private final long accessMaxAge;
    private final long refreshMaxAge;

    public AuthController(AuthService authService, CookieUtil cookieUtil, AppProperties props) {
        this.authService = authService;
        this.cookieUtil = cookieUtil;
        this.accessMaxAge = props.jwt().accessTokenMinutes() * 60L;
        this.refreshMaxAge = props.jwt().refreshTokenDays() * 86400L;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request,
                               HttpServletRequest httpRequest, HttpServletResponse response) {
        LoginOutcome outcome = authService.login(request.email(), request.password(),
                ClientRequestInfo.clientIp(httpRequest), ClientRequestInfo.userAgent(httpRequest));
        writeAuthCookies(response, outcome.tokens());
        return outcome.body();
    }

    @PostMapping("/refresh")
    public Map<String, Object> refresh(
            @CookieValue(name = CookieUtil.REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletRequest httpRequest, HttpServletResponse response) {
        AuthTokens tokens = authService.refresh(refreshToken,
                ClientRequestInfo.clientIp(httpRequest), ClientRequestInfo.userAgent(httpRequest));
        writeAuthCookies(response, tokens);
        return Map.of("success", true);
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(
            @AuthenticationPrincipal AuthPrincipal principal,
            @CookieValue(name = CookieUtil.REFRESH_COOKIE, required = false) String refreshToken,
            HttpServletResponse response) {
        authService.logout(principal != null ? principal.userId() : null, refreshToken);
        response.addHeader(HttpHeaders.SET_COOKIE, cookieUtil.clearAccessCookie().toString());
        response.addHeader(HttpHeaders.SET_COOKIE, cookieUtil.clearRefreshCookie().toString());
        return Map.of("success", true);
    }

    @PostMapping("/password/forgot")
    public Map<String, Object> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request.email());
        return Map.of("success", true);
    }

    @PostMapping("/password/reset")
    public Map<String, Object> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.token(), request.newPassword());
        return Map.of("success", true);
    }

    @PostMapping("/password/change")
    public Map<String, Object> changePassword(@AuthenticationPrincipal AuthPrincipal principal,
                                              @Valid @RequestBody ChangePasswordRequest request) {
        requireAuth(principal);
        authService.changePassword(principal.userId(), request.currentPassword(), request.newPassword());
        return Map.of("success", true);
    }

    @PostMapping("/pdpa/accept")
    public Map<String, Object> acceptPdpa(@AuthenticationPrincipal AuthPrincipal principal,
                                          @Valid @RequestBody PdpaAcceptRequest request,
                                          HttpServletRequest httpRequest) {
        requireAuth(principal);
        authService.acceptPdpa(principal.userId(), request.version(),
                ClientRequestInfo.clientIp(httpRequest));
        return Map.of("success", true);
    }

    /** Issues the non-httpOnly CSRF cookie for the SPA to read on bootstrap. */
    @GetMapping("/csrf")
    public Map<String, Object> csrf(CsrfToken csrfToken) {
        return Map.of("token", csrfToken.getToken());
    }

    private void writeAuthCookies(HttpServletResponse response, AuthTokens tokens) {
        ResponseCookie access = cookieUtil.accessCookie(tokens.accessToken(), accessMaxAge);
        ResponseCookie refresh = cookieUtil.refreshCookie(tokens.refreshToken(), refreshMaxAge);
        response.addHeader(HttpHeaders.SET_COOKIE, access.toString());
        response.addHeader(HttpHeaders.SET_COOKIE, refresh.toString());
    }

    private void requireAuth(AuthPrincipal principal) {
        if (principal == null) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
    }
}
