package com.albadiego.breakmarket.security;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Filtro de rate limiting (cuotas de uso) en memoria basado en Bucket4j.
 *
 * <p>Cada usuario autenticado se identifica por el claim {@code sub} del JWT y cada
 * petición anónima por la IP remota. Las lecturas (GET/HEAD) y las escrituras
 * (POST/PUT/PATCH/DELETE) tienen cubos independientes.</p>
 *
 * <p>Al superar el límite se responde {@code 429 Too Many Requests} con un
 * Problem Details (RFC 9457) y la cabecera {@code Retry-After} en segundos.</p>
 */
public class RateLimitFilter extends OncePerRequestFilter {

    public static final String RETRY_AFTER_HEADER = "Retry-After";

    private static final Duration WINDOW = Duration.ofMinutes(1);

    /**
     * Rutas de documentación, administración y salud excluidas del rate limiting.
     */
    private static final List<String> EXCLUDED_PATH_PREFIXES =
            List.of("/v3/api-docs", "/scalar", "/actuator", "/health");

    private final int readPerMinute;
    private final int writePerMinute;
    private final ObjectMapper objectMapper;

    private final Map<String, Bucket> readBuckets = new ConcurrentHashMap<>();
    private final Map<String, Bucket> writeBuckets = new ConcurrentHashMap<>();

    public RateLimitFilter(int readPerMinute, int writePerMinute, ObjectMapper objectMapper) {
        this.readPerMinute = Math.max(1, readPerMinute);
        this.writePerMinute = Math.max(1, writePerMinute);
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // Las peticiones preflight CORS no consumen cuota.
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String path = pathWithinApplication(request);
        return EXCLUDED_PATH_PREFIXES.stream()
                .anyMatch(prefix -> path.equals(prefix) || path.startsWith(prefix + "/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        boolean readRequest = isReadRequest(request.getMethod());
        int requestsPerMinute = readRequest ? readPerMinute : writePerMinute;
        Map<String, Bucket> buckets = readRequest ? readBuckets : writeBuckets;

        Bucket bucket = buckets.computeIfAbsent(
                clientKey(request), key -> newBucket(requestsPerMinute));

        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);

        if (probe.isConsumed()) {
            filterChain.doFilter(request, response);
            return;
        }

        writeTooManyRequestsResponse(request, response, requestsPerMinute, probe);
    }

    private Bucket newBucket(int requestsPerMinute) {
        return Bucket.builder()
                .addLimit(limit -> limit
                        .capacity(requestsPerMinute)
                        .refillGreedy(requestsPerMinute, WINDOW))
                .build();
    }

    private void writeTooManyRequestsResponse(HttpServletRequest request, HttpServletResponse response,
                                              int requestsPerMinute, ConsumptionProbe probe)
            throws IOException {
        long retryAfterSeconds = retryAfterSeconds(probe);

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(RETRY_AFTER_HEADER, Long.toString(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS,
                "Se ha superado el límite de %d peticiones por minuto. Inténtalo de nuevo en %d segundos."
                        .formatted(requestsPerMinute, retryAfterSeconds));
        problem.setTitle("Demasiadas peticiones");
        problem.setInstance(URI.create(request.getRequestURL().toString()));
        problem.setProperty("retryAfter", retryAfterSeconds);

        objectMapper.writeValue(response.getOutputStream(), problem);
    }

    private static long retryAfterSeconds(ConsumptionProbe probe) {
        long nanosToWait = probe.getNanosToWaitForRefill();
        long secondsToWait = (nanosToWait + 999_999_999L) / 1_000_000_000L;
        return Math.max(1, secondsToWait);
    }

    private static boolean isReadRequest(String method) {
        return "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method);
    }

    /**
     * Identifica al consumidor: {@code user:<sub>} si hay JWT autenticado,
     * {@code ip:<remoteAddr>} en caso contrario.
     */
    private static String clientKey(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {

            if (authentication.getPrincipal() instanceof Jwt jwt
                    && StringUtils.hasText(jwt.getSubject())) {
                return "user:" + jwt.getSubject();
            }

            String name = authentication.getName();
            if (StringUtils.hasText(name) && !"anonymousUser".equals(name)) {
                return "user:" + name;
            }
        }

        return "ip:" + request.getRemoteAddr();
    }

    private static String pathWithinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();

        if (StringUtils.hasText(contextPath) && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }

        return uri;
    }
}
