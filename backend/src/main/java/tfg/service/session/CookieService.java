package tfg.service.session;

import java.util.Optional;

import javax.crypto.spec.SecretKeySpec;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface CookieService {

	String SESSION_COOKIE = "sesionActiva";

	SecretKeySpec getSecretKey();

	String cipher(String plainText);

	String decipher(String cipheredText);

	/**
	 * Creates a new cookie with the basic security configuration. The expiry date
	 * is ciphered along with the value, so the server enforces it too.
	 */
	void createCookie(HttpServletResponse response, String name, String value, int maxDurationSeconds);

	/**
	 * Deletes a cookie from the client
	 *
	 * @param response An HttpServletResponse object to manipulate the cookies.
	 * @param name   Name of the cookie to delete.
	 */
	void deleteCookie(HttpServletResponse response, String name);

	/**
	 * Obtains the value of a specific cookie.
	 *
	 * @param request A HttpServletRequest object to get the cookie out of.
	 * @param name  Name of the cookie to find
	 * @return Value of the cookie or an empty Optional if it doesn't exist, is not
	 *         valid or has expired.
	 */
	Optional<String> getCookieValue(HttpServletRequest request, String name);

	/**
	 * Creates the active session cookie.
	 */
	void createSessionCookie(HttpServletResponse response, String correo);

	/**
	 * Handles the logout cookie deletion.
	 */
	void closeSession(HttpServletResponse response, String nombre);
}
