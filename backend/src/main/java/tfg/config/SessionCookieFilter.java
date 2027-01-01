package tfg.config;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tfg.service.session.CookieService;

/**
 * Deniega por defecto: todo lo que no esté en la lista de rutas públicas exige sesión.
 * Un endpoint nuevo nace protegido aunque nadie se acuerde de este filtro.
 */
@Component
public class SessionCookieFilter extends OncePerRequestFilter {

	private static final Set<String> PUBLIC_PATHS = Set.of(
			"/api/route/fullData",
			"/api/route/share",
			"/api/oil/gasolineras/radio/coords",
			"/swagger-ui.html");

	// Swagger está desactivado en producción: allí estas rutas dan 404.
	private static final List<String> PUBLIC_PREFIXES = List.of(
			"/auth/",
			"/api/route/shared/",
			"/api/route-options/",
			"/swagger-ui/",
			"/v3/api-docs");

	private final CookieService cookieService;

	public SessionCookieFilter(CookieService cookieService) {
		this.cookieService = cookieService;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return "OPTIONS".equalsIgnoreCase(request.getMethod());
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain)
					throws ServletException, IOException {

		String path = decodedPath(request);

		// Spring decodifica la URL antes de elegir el controlador. Si llega escrita de otra
		// forma (/%61pi/, /api;x=1/, /auth/../api/) se rechaza: así no hay dos lecturas de la misma ruta.
		if (!request.getRequestURI().equals(request.getContextPath() + path)) {
			response.sendError(HttpServletResponse.SC_BAD_REQUEST);
			return;
		}

		if (isPublic(path)) {
			filterChain.doFilter(request, response);
			return;
		}

		if (!path.startsWith("/api/")) {
			response.sendError(HttpServletResponse.SC_NOT_FOUND);
			return;
		}

		if (cookieService.getCookieValue(request, CookieService.SESSION_COOKIE).isEmpty()) {
			response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
			return;
		}

		filterChain.doFilter(request, response);
	}

	private static boolean isPublic(String path) {
		return PUBLIC_PATHS.contains(path) || PUBLIC_PREFIXES.stream().anyMatch(path::startsWith);
	}

	private static String decodedPath(HttpServletRequest request) {
		String pathInfo = request.getPathInfo();
		return pathInfo == null ? request.getServletPath() : request.getServletPath() + pathInfo;
	}
}
