package tfg.validation;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tfg.domain.dto.maps.routes.Coords;
import tfg.domain.dto.maps.routes.autocomplete.PlaceSelection;
import tfg.domain.dto.maps.routes.savedRoutes.PointDTO;

/**
 * Límites de lo que se acepta de un usuario. La web ya los respeta, pero a la API se le puede
 * llamar sin la web: cada punto de más son llamadas de más a APIs con cuota.
 */
public final class RequestLimits {

	private static final int MAX_RADIUS_KM = 15; // máximo del deslizador de la web
	private static final int MAX_WAYPOINTS = 5;
	private static final int MAX_POINTS = MAX_WAYPOINTS + 2;
	private static final int MAX_LEG_COORDS = MAX_POINTS * 2; // inicio y fin de cada tramo
	private static final int MAX_TEXT = 255; // tamaño de las columnas de texto
	private static final Pattern PLACE_ID = Pattern.compile("[A-Za-z0-9_-]{1,512}");
	private static final Set<String> POINT_TYPES = Set.of("ORIGIN", "WAYPOINT", "DESTINATION");

	private RequestLimits() {
	}

	public static void require(boolean condition, String message) {
		if (!condition) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
		}
	}

	public static long radius(Long radiusKm) {
		return radiusKm == null ? 1 : Math.clamp(radiusKm, 1, MAX_RADIUS_KM);
	}

	public static String language(String language) {
		return "en".equals(language) ? "en" : "es";
	}

	public static void optionalText(String text) {
		require(text == null || text.length() <= MAX_TEXT, "Texto demasiado largo");
	}

	public static void text(String text) {
		require(text != null && !text.isBlank(), "Falta un texto obligatorio");
		optionalText(text);
	}

	public static void coords(Double lat, Double lng) {
		require(lat != null && lng != null && Math.abs(lat) <= 90 && Math.abs(lng) <= 180,
				"Coordenadas no válidas");
	}

	public static void coords(Coords coords) {
		require(coords != null, "Faltan coordenadas");
		coords(coords.getLat(), coords.getLng());
	}

	public static boolean hasPlaceId(PlaceSelection place) {
		String placeId = place.placeId();
		return placeId != null && !placeId.isBlank() && !"null".equalsIgnoreCase(placeId);
	}

	public static void placeId(String placeId) {
		require(placeId != null && PLACE_ID.matcher(placeId).matches(), "Identificador de lugar no válido");
	}

	public static void place(PlaceSelection place) {
		require(place != null, "Falta un lugar");
		optionalText(place.address());
		optionalText(place.name());
		if (hasPlaceId(place)) {
			placeId(place.placeId());
		}
		if (place.coords() != null) {
			coords(place.coords());
		}
		require(hasPlaceId(place) || place.coords() != null || (place.address() != null && !place.address().isBlank()),
				"Lugar sin identificador, coordenadas ni dirección");
	}

	public static void waypoints(List<PlaceSelection> waypoints) {
		require(waypoints.size() <= MAX_WAYPOINTS, "Demasiadas paradas");
		waypoints.forEach(RequestLimits::place);
	}

	/** Ruta ya calculada que se quiere guardar o compartir, o que se lee de la base de datos. */
	public static void route(List<PointDTO> points, List<Coords> polyline, List<Coords> legs) {
		require(points != null && points.size() <= MAX_POINTS, "Número de puntos no válido");
		for (PointDTO point : points) {
			require(point != null && point.getType() != null && POINT_TYPES.contains(point.getType().toUpperCase(Locale.ROOT)),
					"Tipo de punto no válido");
			place(point.getPlaceSelection());
		}
		require(polyline != null, "Falta el trazado");
		polyline.forEach(RequestLimits::coords);
		require(legs != null && legs.size() <= MAX_LEG_COORDS, "Número de tramos no válido");
		legs.forEach(RequestLimits::coords);
	}
}
