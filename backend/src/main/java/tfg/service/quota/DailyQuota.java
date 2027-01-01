package tfg.service.quota;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Tope diario de llamadas a las APIs externas, para que nadie pueda generar una factura usando
 * la demo. Se cuenta en memoria: si la aplicación se reinicia, el día empieza de cero.
 */
@Component
public class DailyQuota {

	// Lo gratuito al mes en Google (enero de 2027) entre 31 días, y al día en OpenWeather, con margen.
	public enum Api {
		DIRECTIONS(300), // 10.000 al mes
		DIRECTIONS_ADVANCED(150), // 5.000 al mes: rutas con paradas optimizadas
		GEOCODING(300), // 10.000 al mes
		PLACE_DETAILS(150), // 5.000 al mes
		WEATHER(900), // 1.000 al día
		GAS_STATIONS(20_000); // Precioil es gratuita: se limita por no abusar

		private final int dailyLimit;

		Api(int dailyLimit) {
			this.dailyLimit = dailyLimit;
		}
	}

	private static final Logger log = LoggerFactory.getLogger(DailyQuota.class);

	private final Map<Api, Integer> used = new EnumMap<>(Api.class);
	private LocalDate day = LocalDate.now(ZoneOffset.UTC);

	/** Apunta una llamada, o lanza un 429 si ya se ha gastado el tope de hoy. */
	public synchronized void use(Api api) {
		LocalDate today = LocalDate.now(ZoneOffset.UTC);
		if (!today.equals(day)) {
			used.clear();
			day = today;
		}

		int count = used.merge(api, 1, Integer::sum);
		if (count > api.dailyLimit) {
			if (count == api.dailyLimit + 1) {
				log.warn("[quota] Tope diario alcanzado: {} ({} llamadas)", api, api.dailyLimit);
			}
			throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Tope diario de la demo alcanzado");
		}
	}
}
