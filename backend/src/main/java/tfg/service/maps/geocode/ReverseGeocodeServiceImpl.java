package tfg.service.maps.geocode;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import tfg.entity.maps.reverseGeocode.ReverseGeocodeGroup;
import tfg.service.quota.DailyQuota;
import tfg.service.quota.DailyQuota.Api;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class ReverseGeocodeServiceImpl implements ReverseGeocodeService{

	private static final Logger log = LoggerFactory.getLogger(ReverseGeocodeServiceImpl.class);

	
	private static final String GEOCODE_URL = "https://maps.googleapis.com/maps/api/geocode/json";
	
	@Autowired
    private RestTemplate restTemplate;

	@Autowired
	private DailyQuota dailyQuota;
	
	@Value("${evolutivo.api_key_google}")
	private String API_KEY_GOOGLE;
	
	@Override
	@Cacheable(value = "getAddressFromCoords", unless = "#result == null")
	public Optional<String> getAddress(double lat, double lng) {
		String latlng = lat + "," + lng;
        String url = UriComponentsBuilder
                .fromUriString(GEOCODE_URL)
                .queryParam("latlng", latlng)
                .queryParam("key", API_KEY_GOOGLE)
                .toUriString();
        
        // La dirección solo es informativa: si falla, la ruta se devuelve sin ella.
        ReverseGeocodeGroup response = null;
        try {
        	dailyQuota.use(Api.GEOCODING);
        	response = restTemplate.getForObject(url, ReverseGeocodeGroup.class);
        } catch (RestClientException | ResponseStatusException e) {
        	log.warn("[rev-geocode-service] Geocodificación fallida: {}", e.getMessage());
        }
        
        if (response != null && response.getResults() != null && response.getResults().length > 0) {

			log.info("[rev-geocode-service] [" + LocalDateTime.now().toString() + "] "
					+ "Succesfully found an address for data: +"
					+ "[lat=(" + lat + "), lng=("+ lng +")].");

        	return Optional.of(response.getResults()[0].getFormatted_address());
        }

        log.warn("[rev-geocode-service] [" + LocalDateTime.now().toString() + "] "
        		+ "Couldn't find the address for data: +"
        		+ "[lat=(" + lat + "), lng=("+ lng +")].");
        return Optional.empty();
	}

}
