package tfg.config;

import java.time.Duration;
import java.util.Collection;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import com.github.benmanes.caffeine.cache.Caffeine;

/**
 * Todas las cachés tienen tope: las claves salen de lo que escribe el usuario y,
 * sin límite, cualquiera podría llenar la memoria del servidor.
 */
@Configuration
@EnableCaching
public class CaffeineCacheConfig {

	@Bean(name = "staticCacheManager")
	@Primary
	public CacheManager staticCacheManager() {
		return cacheManager(Caffeine.newBuilder()
				.expireAfterWrite(Duration.ofDays(1))
				.maximumSize(5_000));
	}

	@Bean(name = "climateCacheManager")
	public CacheManager climateCacheManager() {
		return cacheManager(Caffeine.newBuilder()
				.expireAfterWrite(Duration.ofMinutes(30))
				.maximumSize(1_000));
	}

	// Cada entrada puede llevar cientos de gasolineras: se limita el total de gasolineras, no el de entradas.
	@Bean(name = "gasCacheManager")
	public CacheManager gasCacheManager() {
		return cacheManager(Caffeine.newBuilder()
				.expireAfterWrite(Duration.ofHours(1))
				.maximumWeight(50_000)
				.weigher((key, value) -> value instanceof Collection<?> items ? items.size() + 1 : 1));
	}

	private static CacheManager cacheManager(Caffeine<Object, Object> caffeine) {
		CaffeineCacheManager cacheManager = new CaffeineCacheManager();
		cacheManager.setCaffeine(caffeine);
		return cacheManager;
	}
}
