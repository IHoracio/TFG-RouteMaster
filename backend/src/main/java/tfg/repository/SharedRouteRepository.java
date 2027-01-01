package tfg.repository;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import tfg.entity.maps.routes.SharedRoute;

@Repository
public interface SharedRouteRepository extends JpaRepository<SharedRoute, String> {

	@Query("select s.token from SharedRoute s order by s.createdAt")
	List<String> findOldestTokens(Limit limit);
}
