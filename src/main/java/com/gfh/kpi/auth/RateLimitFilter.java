package com.gfh.kpi.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gfh.kpi.common.config.AppProperties;
import com.gfh.kpi.common.exception.ErrorCode;
import com.gfh.kpi.common.exception.ErrorResponse;
import com.gfh.kpi.common.web.ClientRequestInfo;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Per-IP rate limit on {@code POST /api/v1/auth/login} (default 5 per 15 minutes). */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final String LOGIN_PATH = "/api/v1/auth/login";

    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper;
    private final int maxAttempts;
    private final Duration window;

    public RateLimitFilter(AppProperties props, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.maxAttempts = props.rateLimit().loginMaxAttempts();
        this.window = Duration.ofMinutes(props.rateLimit().loginWindowMinutes());
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain) throws ServletException, IOException {
        if (!HttpMethod.POST.matches(request.getMethod()) || !LOGIN_PATH.equals(request.getRequestURI())) {
            chain.doFilter(request, response);
            return;
        }
        Bucket bucket = buckets.computeIfAbsent(ClientRequestInfo.clientIp(request), ip -> newBucket());
        if (bucket.tryConsume(1)) {
            chain.doFilter(request, response);
        } else {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getWriter(), ErrorResponse.of(ErrorCode.TOO_MANY_REQUESTS, null));
        }
    }

    private Bucket newBucket() {
        Bandwidth limit = Bandwidth.builder()
                .capacity(maxAttempts)
                .refillIntervally(maxAttempts, window)
                .build();
        return Bucket.builder().addLimit(limit).build();
    }
}
