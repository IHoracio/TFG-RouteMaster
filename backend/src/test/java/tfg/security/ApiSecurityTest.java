package tfg.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Con un Tomcat de verdad: cómo se lee la URL depende de él, y MockMvc no lo usa. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
		"evolutivo.auth.secret-cookie-key=1234567890123456",
		"cors.allowed.origins=" + ApiSecurityTest.WEB })
@ActiveProfiles("test")
class ApiSecurityTest {

	static final String WEB = "https://web.example";

	private static final String PASSWORD = "Contrasena-1";
	private static final String PLACE = """
			{"placeId": "ChIJgTwKgJcpQg0RaSKMYcHeNsQ", "address": "Madrid"}""";

	private final HttpClient client = HttpClient.newHttpClient();

	@Value("${local.server.port}")
	private int port;

	@MockitoBean // ninguna llamada sale a Internet
	private RestTemplate restTemplate;

	@ParameterizedTest
	@ValueSource(strings = { "/api/users/get", "/api/savedRoute", "/api/oil/gasolineras/marcas", "/api/no-existe" })
	void withoutSession_isUnauthorized(String path) throws Exception {
		assertEquals(401, get(path, "").statusCode());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/%61pi/users/get", "/api;x=1/users/get", "/auth/../api/users/get",
			"/auth/%2e%2e/api/users/get", "//api/users/get" })
	void disguisedPath_isRejected(String path) throws Exception {
		assertEquals(400, get(path, login("disguised@example.com")).statusCode());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/api/users/all", "/api/weather/coords?lat=40&lng=-3", "/routes/weather", "/actuator" })
	void removedEndpoint_isNotFound(String path) throws Exception {
		assertEquals(404, get(path, login("removed@example.com")).statusCode());
	}

	@Test
	void forgedCookie_isUnauthorized() throws Exception {
		assertEquals(401, get("/api/users/get", "sesionActiva=YWRtaW5AZXhhbXBsZS5jb20=").statusCode());
	}

	@Test
	void savedRoute_isOnlyForItsOwner() throws Exception {
		String owner = login("owner@example.com");
		String other = login("other@example.com");
		HttpResponse<String> saved = send("POST", "/api/savedRoute/save", owner, """
				{"name": "Mi ruta", "totalDistance": "1 km", "totalDuration": "1 min", "polylineCoords": [],
				 "legCoords": [], "puntosDTO": [{"type": "ORIGIN", "placeSelection": %s}]}""".formatted(PLACE));
		String routeId = new ObjectMapper().readTree(saved.body()).get("routeId").asText();

		assertEquals(404, get("/api/savedRoute/execute/" + routeId, other).statusCode());
		send("DELETE", "/api/savedRoute/delete/" + routeId, other, "");
		assertEquals(404, send("POST", "/api/savedRoute/rename?newName=x&routeId=" + routeId, other, "").statusCode());

		assertEquals(200, get("/api/savedRoute/execute/" + routeId, owner).statusCode());
	}

	@Test
	void savedRoutes_areListedWithTheirPointsButWithoutTheirGeometry() throws Exception {
		String user = login("list@example.com");
		for (String name : List.of("Primera", "Segunda")) {
			assertEquals(200, send("POST", "/api/savedRoute/save", user, """
					{"name": "%s", "totalDistance": "1 km", "totalDuration": "1 min",
					 "polylineCoords": [{"lat": 40.123456, "lng": -3}], "legCoords": [],
					 "puntosDTO": [{"type": "ORIGIN", "placeSelection": %s}, {"type": "DESTINATION", "placeSelection": %s}]}"""
					.formatted(name, PLACE, PLACE)).statusCode());
		}

		String list = get("/api/savedRoute", user).body();
		JsonNode routes = new ObjectMapper().readTree(list);

		assertEquals(2, routes.size());
		assertEquals("Primera", routes.get(0).get("name").asText());
		assertEquals("DESTINATION", routes.get(0).get("points").get(1).get("type").asText());
		assertEquals("Madrid", routes.get(0).get("points").get(1).get("placeSelection").get("address").asText());
		assertFalse((list + get("/api/users/get", user).body()).contains("40.123456"));
	}

	@Test
	void route_withMoreStopsThanTheWebAllows_isBadRequest() throws Exception {
		calculateRoute(PLACE, 5);
		verify(restTemplate).getForObject(any(URI.class), any()); // llega a Google

		assertEquals(400, calculateRoute(PLACE, 6).statusCode());
		verifyNoMoreInteractions(restTemplate);
	}

	@Test
	void invalidData_isBadRequestInsteadOfServerError() throws Exception {
		assertEquals(400, calculateRoute("null", 0).statusCode());
		assertEquals(400, send("POST", "/api/route/share", "", "{}").statusCode());
		assertEquals(400, send("POST", "/auth/login", "", "{\"user\": \"a@example.com\"}").statusCode());
		assertEquals(400, get("/api/oil/gasolineras/radio/coords?latitud=400&longitud=0", "").statusCode());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/api/users/get", "/api/oil/gasolineras/radio/coords?latitud=400&longitud=0" })
	void errors_canBeReadByTheWeb(String path) throws Exception {
		HttpResponse<String> response = get(path, "");

		assertTrue(response.statusCode() >= 400);
		assertEquals(WEB, response.headers().firstValue("Access-Control-Allow-Origin").orElse("falta"));
	}

	private HttpResponse<String> calculateRoute(String origin, int stops) throws IOException, InterruptedException {
		return send("POST", "/api/route/fullData", "", """
				{"origin": %s, "destination": %s, "waypoints": [%s], "language": "es", "gasRadius": 1,
				 "optimizeWaypoints": false, "optimizeRoute": false, "avoidTolls": false}"""
				.formatted(origin, PLACE, String.join(",", Collections.nCopies(stops, PLACE))));
	}

	private String login(String email) throws IOException, InterruptedException {
		send("POST", "/auth/register", "", """
				{"email": "%s", "password": "%s", "passwordConfirmation": "%s", "name": "A", "surname": "B"}"""
				.formatted(email, PASSWORD, PASSWORD));
		HttpResponse<String> response = send("POST", "/auth/login", "", """
				{"user": "%s", "password": "%s"}""".formatted(email, PASSWORD));

		String cookie = response.headers().firstValue("Set-Cookie").orElseThrow();
		return cookie.substring(0, cookie.indexOf(';'));
	}

	private HttpResponse<String> get(String path, String cookie) throws IOException, InterruptedException {
		return send("GET", path, cookie, "");
	}

	private HttpResponse<String> send(String method, String path, String cookie, String body)
			throws IOException, InterruptedException {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.method(method, BodyPublishers.ofString(body))
				.header("Content-Type", "application/json")
				.header("Origin", WEB);
		if (!cookie.isEmpty()) {
			request.header("Cookie", cookie);
		}
		return client.send(request.build(), BodyHandlers.ofString());
	}
}
