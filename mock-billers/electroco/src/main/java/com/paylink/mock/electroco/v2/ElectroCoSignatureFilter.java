package com.paylink.mock.electroco.v2;

import java.io.IOException;
import java.time.Clock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Rejects every /api/v2 request that is not signed with the shared secret (see {@link HmacSigner}),
 * or whose timestamp is too far from ElectroCo's clock (stops replaying an old request).
 */
@Component
public class ElectroCoSignatureFilter extends OncePerRequestFilter {

    private final String secret;
    private final long maxSkewSeconds;
    private final Clock clock;

    public ElectroCoSignatureFilter(@Value("${electroco.v2.secret}") String secret,
                                    @Value("${electroco.v2.max-clock-skew-seconds}") long maxSkewSeconds,
                                    Clock clock) {
        this.secret = secret;
        this.maxSkewSeconds = maxSkewSeconds;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/v2/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        CachedBodyRequest cached = new CachedBodyRequest(request,
                StreamUtils.copyToByteArray(request.getInputStream()));
        String timestamp = request.getHeader(HmacSigner.TIMESTAMP_HEADER);
        if (!isFresh(timestamp)) {
            reject(response, "Missing or expired " + HmacSigner.TIMESTAMP_HEADER + " header");
            return;
        }
        String pathAndQuery = request.getQueryString() == null
                ? request.getRequestURI()
                : request.getRequestURI() + "?" + request.getQueryString();
        String expected = HmacSigner.sign(secret,
                HmacSigner.stringToSign(request.getMethod(), pathAndQuery, timestamp, cached.bodyAsString()));
        if (!HmacSigner.matches(expected, request.getHeader(HmacSigner.SIGNATURE_HEADER))) {
            reject(response, "Signature does not match");
            return;
        }
        chain.doFilter(cached, response);
    }

    private boolean isFresh(String timestamp) {
        if (timestamp == null) {
            return false;
        }
        try {
            long seconds = Long.parseLong(timestamp.trim());
            return Math.abs(clock.instant().getEpochSecond() - seconds) <= maxSkewSeconds;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static void reject(HttpServletResponse response, String detail) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":{\"code\":\"INVALID_SIGNATURE\",\"detail\":\"" + detail + "\"}}");
    }
}
