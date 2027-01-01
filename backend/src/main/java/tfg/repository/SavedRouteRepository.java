package tfg.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import tfg.domain.dto.maps.routes.autocomplete.PlaceSelection;
import tfg.entity.maps.routes.Point;
import tfg.entity.maps.routes.SavedRoute;
import tfg.entity.user.User;

@Repository
public interface SavedRouteRepository extends JpaRepository<SavedRoute, Long> {

	List<SavedRoute> findByUser(User user);

	Optional<SavedRoute> findByRouteId(String routeId);

	Optional<SavedRoute> findByRouteIdAndUser(String routeId, User user);

	long countByUser(User user);

	/** Una fila por punto y sin el trazado, que pesa varios MB por ruta y en el listado no se usa. */
	@Query("""
			select r.routeId as routeId, r.name as name, r.totalDistance as totalDistance,
				r.totalDuration as totalDuration, p.type as type, p.placeSelection as placeSelection
			from SavedRoute r join r.puntos p
			where r.user = :user
			order by r.id, p.id""")
	List<SavedRoutePoint> findPointsByUser(User user);

	interface SavedRoutePoint {
		String getRouteId();
		String getName();
		String getTotalDistance();
		String getTotalDuration();
		Point.TypePoint getType();
		PlaceSelection getPlaceSelection();
	}
}
