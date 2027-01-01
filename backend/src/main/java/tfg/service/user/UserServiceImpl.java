package tfg.service.user;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tfg.domain.dto.gasolineras.FavouriteGasStationRequest;
import tfg.domain.dto.gasolineras.UserSavedGasStationDto;
import tfg.domain.dto.maps.routes.Coords;
import tfg.domain.dto.maps.routes.autocomplete.PlaceSelection;
import tfg.domain.dto.user.UserBasicInfoDTO;
import tfg.domain.dto.user.UserDTO;
import tfg.domain.dto.user.UserResponseDTO;
import tfg.entity.gasolinera.Gasolinera;
import tfg.entity.gasolinera.UserSavedGasStation;
import tfg.entity.maps.routes.RoutePreferences;
import tfg.entity.user.User;
import tfg.entity.user.UserPreferences;
import tfg.entity.user.UserPreferences.Language;
import tfg.entity.user.UserPreferences.Theme;
import tfg.enums.FuelType;
import tfg.enums.MapViewType;
import tfg.repository.GasolineraRepository;
import tfg.repository.UserRepository;
import tfg.service.gasolineras.GasolineraService;
import tfg.validation.RequestLimits;

@Service
public class UserServiceImpl implements UserService {

    private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);

	private static final int MAX_USERS = 1_000;
	private static final int MAX_SAVED_GAS_STATIONS = 50;
	private static final int MAX_PREFERRED_BRANDS = 50;
	private static final int MAX_PASSWORD_BYTES = 72; // BCrypt no admite más
	
	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;
	
	@Autowired
	private GasolineraRepository gasolineraRepository;
	
	@Autowired
	private GasolineraService gasolineraService;

	@Override
	public User save(User user) {
		
		log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
                + "Attempting to save user with email: " + user.getEmail());

		if (user.getPassword() != null && !user.getPassword().startsWith("\"^\\\\$2[aby]\\\\$.*\"")) {
			log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
                    + "Encoding password for user: " + user.getEmail());
			user.setPassword(passwordEncoder.encode(user.getPassword()));
		}
		return userRepository.save(user);
	}
	
	@Override
	public Optional<UserBasicInfoDTO> getSimpleInfo(String email) {
		log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
                + "Attempting to retrieve user by email: " + email);
		
		Optional<User> user = userRepository.findByEmail(email);
		
		if (user.isEmpty()) {
	        log.warn("[user-service] [" + LocalDateTime.now().toString() + "] "
	                + "User not found with email: " + email);
			return Optional.empty();
		}
		
		UserBasicInfoDTO simpleUser = new UserBasicInfoDTO(
				email, 
				user.get().getName(), 
				user.get().getSurname()
		);
		log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
				+ "User found with email: " + email);
		return Optional.of(simpleUser);
	}

	@Override
	public Optional<UserResponseDTO> getByEmail(String email) {
		log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
                + "Attempting to retrieve user by email: " + email);
		Optional<User> user = userRepository.findByEmail(email);

	    if (user.isPresent()) {
	        log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
	                + "User found with email: " + email);

	        return Optional.of(mapToResponseDTO(user.get()));
	    } else {
	        log.warn("[user-service] [" + LocalDateTime.now().toString() + "] "
	                + "User not found with email: " + email);

	        return Optional.empty();
	    }
	}

	@Override
	public Optional<User> getEntityByEmail(String email) {
	    log.info("[user-service] Attempting to retrieve USER ENTITY by email: {}", email);
	    return userRepository.findByEmail(email);
	}

	@Override
	public List<UserResponseDTO> getAll() {
		 log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
	                + "Attempting to retrieve all users.");
		 return userRepository.findAll().stream()
		            .map(this::mapToResponseDTO)
		            .toList();
	}

	@Override
	@Transactional
	public Optional<User> createUser(UserDTO userDTO) {
		log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
                + "Attempting to create user with email: " + userDTO.getEmail());
		
		if (!isValidEmail(userDTO.getEmail())) {
	        log.warn("[user-service] [" + LocalDateTime.now() + "] Invalid email format: " + userDTO.getEmail());
	        return Optional.empty();
	    }

	    if (!isValidPassword(userDTO.getPassword())) {
	        log.warn("[user-service] [" + LocalDateTime.now() + "] Invalid password for user: " + userDTO.getEmail());
	        return Optional.empty();
	    }
	    
		if (!userDTO.getPassword().equals(userDTO.getPasswordConfirmation())) {
		    log.warn("[user-service] [" + LocalDateTime.now() + "] Passwords do not match for user: " + userDTO.getEmail());
		    return Optional.empty();
		}
		
		if (userRepository.findByEmail(userDTO.getEmail()).isPresent()) {
			log.warn("[user-service] [" + LocalDateTime.now().toString() + "] "
                    + "User already exists with email: " + userDTO.getEmail());
	        return Optional.empty();
	    }
		
		RequestLimits.text(userDTO.getEmail());
		RequestLimits.optionalText(userDTO.getName());
		RequestLimits.optionalText(userDTO.getSurname());

		if (userRepository.count() >= MAX_USERS) {
			log.warn("[user-service] No se admiten más cuentas: hay {}", MAX_USERS);
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "La demo no admite más cuentas");
		}

	    User user = new User();
		user.setName(userDTO.getName());
		user.setSurname(userDTO.getSurname());
		user.setPassword(userDTO.getPassword());
		user.setEmail(userDTO.getEmail());
	    
	    RoutePreferences prefs = new RoutePreferences();
	    
	    prefs.setPreferredBrands(List.of());
	    prefs.setFuelType(FuelType.ALL);
        prefs.setRadioKm(2);
        prefs.setMaxPrice(3.0);
        prefs.setMapView(MapViewType.MAP);
        prefs.setAvoidTolls(false);
        
        user.setRoutePreferences(prefs);
        
        UserPreferences defaultPrefs = new UserPreferences();
        defaultPrefs.setTheme(Theme.LIGHT);
        defaultPrefs.setLanguage(Language.ES);

        user.setUserPreferences(defaultPrefs);

        log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
                + "User successfully created with email: " + userDTO.getEmail());
        
	    return Optional.of(save(user));
	}
	
	
	
	@Override
	@Transactional
	public void updateRoutePreferences(
	        User user,
	        List<String> preferredBrands,
	        int radioKm,
	        FuelType fuelType,
	        double maxPrice,
	        MapViewType mapView,
	        boolean avoidTolls
	) {

		log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
                + "Attempting to update route preferences for user: " + user.getEmail());

		RequestLimits.require(preferredBrands.size() <= MAX_PREFERRED_BRANDS, "Demasiadas marcas");
		preferredBrands.forEach(RequestLimits::text);
		RequestLimits.require(maxPrice >= 0 && maxPrice <= 1_000, "Precio no válido");

	    RoutePreferences prefs = user.getRoutePreferences();
	    if (prefs == null) {
	        prefs = new RoutePreferences();
	        user.setRoutePreferences(prefs);
	    }
	    prefs.setPreferredBrands(preferredBrands);
	    prefs.setRadioKm((int) RequestLimits.radius((long) radioKm));
	    prefs.setFuelType(fuelType);
	    prefs.setMaxPrice(maxPrice);
	    prefs.setMapView(mapView);
	    prefs.setAvoidTolls(avoidTolls);

        userRepository.save(user);
    }
	
	@Override
	@Transactional
	public void updateUserPreferences(
	        User user,
	        Theme theme,
	        Language language
	) {
		log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
                + "Attempting to update user preferences for user: " + user.getEmail());
		
	    UserPreferences prefs = user.getUserPreferences();
	    if (prefs == null) {
	        prefs = new UserPreferences();
	        user.setUserPreferences(prefs);
	    }
	    prefs.setTheme(theme);
	    prefs.setLanguage(language);
	    
	    userRepository.save(user);
	}
	
	@Override
	public Optional<RoutePreferences> getDefaultPreferences() {
		 RoutePreferences prefs = new RoutePreferences();
		 prefs.setPreferredBrands(List.of());
	     prefs.setRadioKm(1);
	     prefs.setFuelType(FuelType.ALL);
	     prefs.setMaxPrice(3.0);
	     prefs.setMapView(MapViewType.MAP);
	     prefs.setAvoidTolls(false);

	     return Optional.of(prefs);

		
		
	}
	
	@Override
	@Transactional
	public void removeGasStation(String email, String alias) {
		log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
                + "Attempting to remove gas station with alias '" + alias
                + "' for user: " + email);
		
	    Optional<User> user = userRepository.findByEmail(email);
	    
	    if (user.isPresent()) {
	    	user.get().getSavedGasStations().removeIf(sg -> sg.getAlias().equalsIgnoreCase(alias));
	    	userRepository.save(user.get());
	    } else {
            log.warn("[user-service] [" + LocalDateTime.now().toString() + "] "
                    + "No user found while removing gas station for email: " + email);
        }
	}
	
	@Override
	@Transactional(readOnly = true)
	public List<UserSavedGasStationDto> getSavedGasStations(String email) {
	    log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
	            + "Attempting to retrieve saved gas stations for user: " + email);
	    
	    return userRepository.findByEmail(email)
	            .map(user -> user.getSavedGasStations().stream()
	                    .map(this::mapToDto) // Usamos el método de mapeo dedicado
	                    .toList()
	            )
	            .orElse(List.of());
	}

	/**
	 * Mapea la entidad de base de datos al DTO que espera el Frontend,
	 * reconstruyendo el objeto PlaceSelection necesario para las rutas.
	 */
	private UserSavedGasStationDto mapToDto(UserSavedGasStation sg) {
	    Gasolinera g = sg.getGasolinera();
	    
	    // 1. Reconstruimos el objeto Coords
	    Coords coords = new Coords(
	        sg.getSelectedLat() != null ? sg.getSelectedLat() : g.getLatitud(),
	        sg.getSelectedLng() != null ? sg.getSelectedLng() : g.getLongitud()
	    );

	    // 2. Reconstruimos el PlaceSelection (Record)
	    PlaceSelection ps = new PlaceSelection(
	    	sg.getGooglePlaceId(),
	        sg.getSelectedAddress() != null ? sg.getSelectedAddress() : g.getDireccion(),
	        g.getNombreEstacion(),
	        coords
	    );

	    // 3. Creamos el DTO de salida
	    return new UserSavedGasStationDto(
	            sg.getAlias(),
	            g.getIdEstacion(),
	            g.getNombreEstacion(),
	            g.getMarca(),
	            g.getDireccion(),
	            ps
	    );
	}
	
	@Override
	@Transactional
	public Optional<String> saveGasStation(String email, FavouriteGasStationRequest dto) {
		log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
	            + "Attempting to save gas station with id " + dto.getIdEstacion()
	            + " and alias '" + dto.getAlias() + "' for user: " + email);
		RequestLimits.text(dto.getAlias());
		RequestLimits.require(dto.getIdEstacion() != null, "Falta la gasolinera");
		if (dto.getPlaceSelection() != null) {
			RequestLimits.place(dto.getPlaceSelection());
		}

		// 1. Buscar al usuario
	    Optional<User> user = userRepository.findByEmail(email);
	    if (user.isEmpty()) {
	        log.warn("[user-service] [" + LocalDateTime.now().toString() + "] "
	                + "No user found with email: " + email);
	        return Optional.of("Usuario no encontrado");
	    }
	    
	    RequestLimits.require(user.get().getSavedGasStations().size() < MAX_SAVED_GAS_STATIONS,
	            "No caben más gasolineras favoritas");

	 // 2. Buscar la gasolinera (primero en local, luego externa si hace falta)
	    Optional<Gasolinera> gasolinera = gasolineraRepository.findByIdEstacion(dto.getIdEstacion());
	    
	    if (gasolinera.isEmpty()) {
	        log.info("[user-service] [" + LocalDateTime.now().toString() + "] "
	                + "Gas station not found locally, attempting external retrieval for id: "
	                + dto.getIdEstacion());
	        gasolinera = gasolineraService.getGasolineraForId(dto.getIdEstacion());
	        gasolinera.ifPresent(gasolineraRepository::save);
	    }
	    
	    if (gasolinera.isEmpty()) {
	        log.error("[user-service] [" + LocalDateTime.now().toString() + "] "
	                + "Gas station could not be found for id: " + dto.getIdEstacion());
	        return Optional.of("Gasolinera no encontrada");
	    }
	    
	    boolean exists = user.get().getSavedGasStations().stream()
	        .anyMatch(g -> g.getAlias().equalsIgnoreCase(dto.getAlias()));

	    if (exists) {
	        log.warn("[user-service] [" + LocalDateTime.now().toString() + "] "
	                + "Alias already exists for user " + email + ": " + dto.getAlias());
	        return Optional.of("Alias ya existente");
	    }

	 // 4. Crear la entidad de relación
	    UserSavedGasStation saved = new UserSavedGasStation();
	    saved.setAlias(dto.getAlias());
	    saved.setUser(user.get());
	    saved.setGasolinera(gasolinera.get());

	    // Mapeamos los datos de PlaceSelection del DTO a la Entidad
	    if (dto.getPlaceSelection() != null) {
	        saved.setGooglePlaceId(dto.getPlaceSelection().placeId());
	        saved.setSelectedAddress(dto.getPlaceSelection().address());
	        
	        if (dto.getPlaceSelection().coords() != null) {
	            saved.setSelectedLat(dto.getPlaceSelection().coords().getLat());
	            saved.setSelectedLng(dto.getPlaceSelection().coords().getLng());
	        }
	    }

	    user.get().getSavedGasStations().add(saved);
	    userRepository.save(user.get());
	    
	    return Optional.empty();
	}
	
	@Override
	@Transactional
	public boolean renameGasStation(String email, String oldAlias, String newAlias) {
		RequestLimits.text(newAlias);

		boolean existsNewAlias = getSavedGasStations(email)
				.stream()
				.filter(gStation -> gStation.getAlias().equals(newAlias))
				.count() > 0;
			
		if (existsNewAlias) {
			return false;
		}

		Optional<UserSavedGasStationDto> objective = getSavedGasStations(email)
				.stream()
				.filter(gStation -> gStation.getAlias().equals(oldAlias))
				.findFirst();
		
	    Optional<User> user = userRepository.findByEmail(email);
	    
	    if (user.isEmpty() || objective.isEmpty()) {
            log.warn("[user-service] [" + LocalDateTime.now().toString() + "] "
                    + "No user or gas station found while removing gas station "
                    + "for email: " + email);
            return false;
        }

	    Optional<UserSavedGasStation> oldGS = user.get().getSavedGasStations()
	    		.stream()
	    		.filter(gs -> gs.getAlias().equals(oldAlias))
	    		.findFirst();

	    oldGS.get().setAlias(newAlias);
	    userRepository.save(user.get());

		return true;
	}
	
	private UserResponseDTO mapToResponseDTO(User user) {
	    return new UserResponseDTO(
	        user.getEmail(),
	        user.getName(),
	        user.getSurname(),
	        user.getSavedGasStations()
	    );
	}
	
	private boolean isValidEmail(String email) {
	    String emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$";
	    return email != null && email.matches(emailRegex);
	}

	private boolean isValidPassword(String password) {
	    if (password == null || password.length() < 8) return false;
	    boolean hasLetter = password.chars().anyMatch(Character::isLetter);
	    boolean hasDigit = password.chars().anyMatch(Character::isDigit);
	    boolean fitsInBCrypt = password.getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES;
	    return hasLetter && hasDigit && fitsInBCrypt;
	}
}

