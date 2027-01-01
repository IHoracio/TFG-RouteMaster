package tfg.validation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tfg.domain.dto.maps.routes.Coords;
import tfg.domain.dto.maps.routes.autocomplete.PlaceSelection;
import tfg.domain.dto.maps.routes.savedRoutes.PointDTO;

class RequestLimitsTest {

	private static final Coords MADRID = new Coords(40.4168, -3.7038);
	private static final PlaceSelection PLACE = new PlaceSelection("ChIJgTwKgJcpQg0RaSKMYcHeNsQ", "Madrid", "Madrid", MADRID);

	@Test
	void radius_isKeptBetweenOneAndFifteen() {
		assertEquals(1, RequestLimits.radius(null));
		assertEquals(1, RequestLimits.radius(-5L));
		assertEquals(10, RequestLimits.radius(10L));
		assertEquals(15, RequestLimits.radius(1_000_000L));
	}

	@Test
	void language_isSpanishUnlessEnglishIsAsked() {
		assertEquals("en", RequestLimits.language("en"));
		assertEquals("es", RequestLimits.language("es&appid=otra"));
		assertEquals("es", RequestLimits.language(null));
	}

	@Test
	void place_acceptsIdCoordinatesOrAddress() {
		assertDoesNotThrow(() -> RequestLimits.place(PLACE));
		assertDoesNotThrow(() -> RequestLimits.place(new PlaceSelection("", null, null, MADRID)));
		assertDoesNotThrow(() -> RequestLimits.place(new PlaceSelection("null", "Calle Mayor, 1", null, null)));
	}

	@Test
	void place_rejectsInvalidData() {
		assertBadRequest(() -> RequestLimits.place(null));
		assertBadRequest(() -> RequestLimits.place(new PlaceSelection(null, " ", null, null)));
		assertBadRequest(() -> RequestLimits.place(new PlaceSelection("id&key=otra", "Madrid", null, null)));
		assertBadRequest(() -> RequestLimits.place(new PlaceSelection(null, "a".repeat(256), null, null)));
		assertBadRequest(() -> RequestLimits.place(new PlaceSelection(null, null, null, new Coords(Double.NaN, 0))));
	}

	@Test
	void waypoints_rejectsMoreThanTheWebAllows() {
		assertDoesNotThrow(() -> RequestLimits.waypoints(Collections.nCopies(5, PLACE)));
		assertBadRequest(() -> RequestLimits.waypoints(Collections.nCopies(6, PLACE)));
	}

	@Test
	void route_rejectsMoreLegsThanPossible() {
		List<PointDTO> points = List.of(new PointDTO("origin", PLACE), new PointDTO("DESTINATION", PLACE));

		assertDoesNotThrow(() -> RequestLimits.route(points, List.of(MADRID), Collections.nCopies(14, MADRID)));
		assertBadRequest(() -> RequestLimits.route(points, List.of(MADRID), Collections.nCopies(15, MADRID)));
		assertBadRequest(() -> RequestLimits.route(List.of(new PointDTO("OTHER", PLACE)), List.of(), List.of()));
		assertBadRequest(() -> RequestLimits.route(points, null, List.of()));
	}

	private static void assertBadRequest(Executable executable) {
		assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, executable).getStatusCode());
	}
}
