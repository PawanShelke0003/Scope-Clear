package com.scopeclear.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class RateLimitFilterTest {

	@Test
	void allowsTenRequestsPerMinuteAndBlocksEleventh() throws Exception {
		Settings settings = new Settings();
		AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
		Clock clock = new Clock() {
			@Override
			public ZoneOffset getZone() {
				return ZoneOffset.UTC;
			}

			@Override
			public Clock withZone(java.time.ZoneId zone) {
				return this;
			}

			@Override
			public Instant instant() {
				return now.get();
			}
		};
		RateLimitFilter filter = new RateLimitFilter(settings, clock);
		FilterChain chain = mock(FilterChain.class);

		for (int i = 0; i < 10; i++) {
			MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/analyze");
			req.setRemoteAddr("10.0.0.1");
			MockHttpServletResponse res = new MockHttpServletResponse();
			filter.doFilter(req, res, chain);
			assertThat(res.getStatus()).isEqualTo(200);
		}

		MockHttpServletRequest eleventhReq = new MockHttpServletRequest("POST", "/api/analyze");
		eleventhReq.setRemoteAddr("10.0.0.1");
		MockHttpServletResponse eleventhRes = new MockHttpServletResponse();
		filter.doFilter(eleventhReq, eleventhRes, chain);

		assertThat(eleventhRes.getStatus()).isEqualTo(429);
		assertThat(eleventhRes.getContentAsString()).contains("RATE_LIMITED");
		verify(chain, times(10)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());

		// Different IP is unaffected
		MockHttpServletRequest otherIpReq = new MockHttpServletRequest("POST", "/api/analyze");
		otherIpReq.setRemoteAddr("10.0.0.2");
		MockHttpServletResponse otherIpRes = new MockHttpServletResponse();
		filter.doFilter(otherIpReq, otherIpRes, chain);
		assertThat(otherIpRes.getStatus()).isEqualTo(200);

		// Window resets after 60 seconds
		now.set(now.get().plusSeconds(60));
		MockHttpServletRequest resetReq = new MockHttpServletRequest("POST", "/api/analyze");
		resetReq.setRemoteAddr("10.0.0.1");
		MockHttpServletResponse resetRes = new MockHttpServletResponse();
		filter.doFilter(resetReq, resetRes, chain);
		assertThat(resetRes.getStatus()).isEqualTo(200);
	}

	@Test
	void skipsNonAnalyzePathsAndHandlesNullRemoteAddr() throws Exception {
		RateLimitFilter filter = new RateLimitFilter(new Settings());
		FilterChain chain = mock(FilterChain.class);

		MockHttpServletRequest staticReq = new MockHttpServletRequest("GET", "/index.html");
		assertThat(filter.shouldNotFilter(staticReq)).isTrue();

		MockHttpServletRequest nullIpReq = new MockHttpServletRequest("POST", "/api/analyze");
		nullIpReq.setRemoteAddr(null);
		MockHttpServletResponse res = new MockHttpServletResponse();
		filter.doFilter(nullIpReq, res, chain);
		assertThat(res.getStatus()).isEqualTo(200);
	}
}
