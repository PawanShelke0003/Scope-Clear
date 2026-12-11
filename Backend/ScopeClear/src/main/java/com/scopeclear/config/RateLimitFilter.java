package com.scopeclear.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

	private static final String ANALYZE_PATH = "/api/analyze";
	private static final String UNKNOWN_IP = "unknown";
	private static final int MAX_TRACKED_IPS = 1000;

	private final Settings settings;
	private final Clock clock;
	private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

	@Autowired
	public RateLimitFilter(Settings settings) {
		this(settings, Clock.systemUTC());
	}

	RateLimitFilter(Settings settings, Clock clock) {
		this.settings = settings;
		this.clock = clock;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !ANALYZE_PATH.equals(request.getRequestURI());
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain
	) throws ServletException, IOException {
		String clientIp = request.getRemoteAddr() == null ? UNKNOWN_IP : request.getRemoteAddr();
		long nowSeconds = clock.instant().getEpochSecond();
		long windowSeconds = Math.max(1, settings.getRateLimitWindowSeconds());
		int maxRequests = Math.max(1, settings.getRateLimitMaxRequests());

		if (counters.size() > MAX_TRACKED_IPS) {
			counters.entrySet().removeIf(entry -> nowSeconds - entry.getValue().windowStart() >= windowSeconds);
			if (counters.size() > MAX_TRACKED_IPS) {
				counters.clear();
			}
		}

		WindowCounter updated = counters.compute(clientIp, (ip, existing) -> {
			if (existing == null || nowSeconds - existing.windowStart() >= windowSeconds) {
				return new WindowCounter(nowSeconds, 1);
			}
			int nextCount = Math.min(existing.count() + 1, maxRequests + 1);
			return new WindowCounter(existing.windowStart(), nextCount);
		});

		if (updated.count() > maxRequests) {
			response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
			response.setContentType(MediaType.APPLICATION_JSON_VALUE);
			response.getWriter().write(rateLimitBody(maxRequests, windowSeconds));
			return;
		}

		filterChain.doFilter(request, response);
	}

	private String rateLimitBody(int maxRequests, long windowSeconds) {
		return "{\"error\":\"RATE_LIMITED\",\"message\":\"Rate limit exceeded: max "
				+ maxRequests + " requests per " + windowSeconds + " seconds.\"}";
	}

	private record WindowCounter(long windowStart, int count) {
	}
}
