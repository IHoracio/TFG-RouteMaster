package tfg.service.session;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Service
public class CookieServiceImpl implements CookieService {

	private static final Logger log = LoggerFactory.getLogger(CookieServiceImpl.class);

	private static final int SESSION_SECONDS = 1800; // 30 minutos

	// Separa el valor de su caducidad. No puede aparecer en un email válido.
	private static final char EXPIRY_SEPARATOR = '|';

	@Value("${evolutivo.auth.secret-cookie-key}")
	private String secretString;

	private SecretKeySpec secretKeySpec;

	@Override
	public SecretKeySpec getSecretKey() {
		if (Objects.isNull(secretKeySpec)) {
			secretKeySpec = new SecretKeySpec(secretString.getBytes(StandardCharsets.UTF_8), "AES");
		}
		return secretKeySpec;
	}

	@Override
	public String cipher(String plainText) {
		try {
			// AES-GCM with 12-byte IV and 128-bit tag
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			byte[] iv = new byte[12];
			SecureRandom rnd = new SecureRandom();
			rnd.nextBytes(iv);
			GCMParameterSpec spec = new GCMParameterSpec(128, iv);
			cipher.init(Cipher.ENCRYPT_MODE, getSecretKey(), spec);
			byte[] cipherBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

			// prepend IV to cipher bytes
			byte[] out = new byte[iv.length + cipherBytes.length];
			System.arraycopy(iv, 0, out, 0, iv.length);
			System.arraycopy(cipherBytes, 0, out, iv.length, cipherBytes.length);

			return Base64.getEncoder().encodeToString(out);
		} catch (Exception e) {
			log.error("[cookie-service] Could not cipher the cookie value. Reason: {}", e.toString());
			return "";
		}
	}

	@Override
	public String decipher(String cipheredText) {
		try {
			byte[] all = Base64.getDecoder().decode(cipheredText);
			if (all.length < 13) {
				throw new IllegalArgumentException("Ciphertext too short");
			}
			byte[] iv = Arrays.copyOfRange(all, 0, 12);
			byte[] cipherBytes = Arrays.copyOfRange(all, 12, all.length);

			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			GCMParameterSpec spec = new GCMParameterSpec(128, iv);
			cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), spec);
			byte[] plain = cipher.doFinal(cipherBytes);
			return new String(plain, StandardCharsets.UTF_8);
		} catch (Exception e) {
			log.debug("[cookie-service] Could not decipher the cookie value. Reason: {}", e.toString());
			return "";
		}
	}

	@Override
	public void createCookie(
			HttpServletResponse response, 
			String name, 
			String value, 
			int maxDurationSeconds
			) {
		long expiresAt = Instant.now().getEpochSecond() + maxDurationSeconds;
		addCookie(response, name, cipher(value + EXPIRY_SEPARATOR + expiresAt), maxDurationSeconds);
		log.debug("[cookie-service] Created cookie with name: [{}].", name);
	}

	@Override
	public void deleteCookie(HttpServletResponse response, String name) {
		addCookie(response, name, "", 0);
		log.debug("[cookie-service] Deleted cookie with name: [{}].", name);
	}

	private void addCookie(HttpServletResponse response, String name, String value, int maxAge) {
		// Strict: la web y la API comparten dominio, así que ninguna otra web necesita enviarla.
		ResponseCookie cookie = ResponseCookie
				.from(name, value)
				.path("/")
				.httpOnly(true)
				.secure(true)
				.sameSite("Strict")
				.maxAge(maxAge).build();

		response.addHeader("Set-Cookie", cookie.toString());
	}

	@Override
	public Optional<String> getCookieValue(HttpServletRequest request, String name) {
		if (request.getCookies() == null) {
			return Optional.empty();
		}

		return Arrays.stream(request.getCookies())
				.filter(cookie -> cookie.getName().equals(name))
				.findFirst()
				.flatMap(cookie -> unexpiredValue(decipher(cookie.getValue())));
	}

	private Optional<String> unexpiredValue(String plainText) {
		int separator = plainText.lastIndexOf(EXPIRY_SEPARATOR);
		if (separator < 1) {
			return Optional.empty();
		}
		long expiresAt = Long.parseLong(plainText.substring(separator + 1));
		if (expiresAt <= Instant.now().getEpochSecond()) {
			return Optional.empty();
		}
		return Optional.of(plainText.substring(0, separator));
	}

	@Override
	public void createSessionCookie(HttpServletResponse response, String email) {
		createCookie(response, SESSION_COOKIE, email, SESSION_SECONDS);
	}

	@Override
	public void closeSession(HttpServletResponse response, String name) {
		deleteCookie(response, name);
	}
}
