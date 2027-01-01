package tfg.quota;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import tfg.service.quota.DailyQuota;
import tfg.service.quota.DailyQuota.Api;

class DailyQuotaTest {

	private final DailyQuota quota = new DailyQuota();

	@BeforeEach
	void useWholeDirectionsQuota() {
		for (int i = 0; i < 300; i++) {
			quota.use(Api.DIRECTIONS);
		}
	}

	@Test
	void use_aboveLimit_isRejectedOnlyForThatApi() {
		ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> quota.use(Api.DIRECTIONS));

		assertEquals(HttpStatus.TOO_MANY_REQUESTS, e.getStatusCode());
		assertDoesNotThrow(() -> quota.use(Api.GEOCODING));
	}

	@Test
	void use_nextDay_startsFromZero() {
		ReflectionTestUtils.setField(quota, "day", LocalDate.now(ZoneOffset.UTC).minusDays(1));

		assertDoesNotThrow(() -> quota.use(Api.DIRECTIONS));
	}
}
