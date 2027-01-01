package tfg.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tfg.service.session.CookieServiceImpl;

class CookieServiceImplTest {

    private CookieServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CookieServiceImpl();
        ReflectionTestUtils.setField(service, "secretString", "1234567890123456");
    }

    @Test
    void cipherAndDecipher_shouldReturnOriginalText() {
        String plainText = "test@example.com";

        String ciphered = service.cipher(plainText);
        assertNotNull(ciphered);
        assertNotEquals(plainText, ciphered);

        String deciphered = service.decipher(ciphered);
        assertEquals(plainText, deciphered);
    }

    @Test
    void decipher_invalidCipher_shouldReturnEmpty() {
        String result = service.decipher("invalidciphertext");
        assertEquals("", result);
    }

    @Test
    void createCookie_shouldAddHeader() {
        HttpServletResponse response = mock(HttpServletResponse.class);

        service.createCookie(response, "myCookie", "test@example.com", 3600);

        verify(response).addHeader(eq("Set-Cookie"), contains("myCookie"));
    }

    @Test
    void deleteCookie_shouldAddHeaderWithMaxAge0() {
        HttpServletResponse response = mock(HttpServletResponse.class);

        service.deleteCookie(response, "myCookie");

        verify(response).addHeader(eq("Set-Cookie"), contains("Max-Age=0"));
        verify(response).addHeader(eq("Set-Cookie"), contains("myCookie"));
    }

    @Test
    void getCookieValue_createdCookie_shouldReturnOriginalValue() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        service.createCookie(response, "testCookie", "hello@world.com", 3600);

        String cookieValue = response.getCookie("testCookie").getValue();

        assertEquals(Optional.of("hello@world.com"), readCookie(cookieValue));
    }

    @Test
    void getCookieValue_expiredCookie_shouldReturnEmpty() {
        long oneSecondAgo = Instant.now().getEpochSecond() - 1;

        assertTrue(readCookie(service.cipher("hello@world.com|" + oneSecondAgo)).isEmpty());
    }

    @Test
    void getCookieValue_cookieWithoutExpiry_shouldReturnEmpty() {
        assertTrue(readCookie(service.cipher("hello@world.com")).isEmpty());
    }

    @Test
    void getCookieValue_tamperedCookie_shouldReturnEmpty() {
        long tomorrow = Instant.now().getEpochSecond() + 86_400;
        String cookieValue = service.cipher("hello@world.com|" + tomorrow);
        char tampered = cookieValue.charAt(20) == 'A' ? 'B' : 'A';

        assertTrue(readCookie(cookieValue.substring(0, 20) + tampered + cookieValue.substring(21)).isEmpty());
    }

    private Optional<String> readCookie(String cookieValue) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("testCookie", cookieValue));
        return service.getCookieValue(request, "testCookie");
    }

    @Test
    void getCookieValue_missingCookie_shouldReturnEmpty() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getCookies()).thenReturn(null);

        Optional<String> value = service.getCookieValue(request, "anyCookie");
        assertTrue(value.isEmpty());
    }

    @Test
    void createSessionCookie_shouldCallCreateCookie() {
        HttpServletResponse response = mock(HttpServletResponse.class);

        service.createSessionCookie(response, "user@example.com");

        verify(response).addHeader(eq("Set-Cookie"), contains("sesionActiva"));
    }

    @Test
    void closeSession_shouldCallDeleteCookie() {
        HttpServletResponse response = mock(HttpServletResponse.class);

        service.closeSession(response, "sesionActiva");

        verify(response).addHeader(eq("Set-Cookie"), contains("sesionActiva"));
    }
}
