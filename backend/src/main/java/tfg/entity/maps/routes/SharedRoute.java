package tfg.entity.maps.routes;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.*;

@Entity
@Table(name = "rutas_compartidas")
public class SharedRoute {

    @Id
    private String token;

    @Column(columnDefinition = "LONGTEXT")
    private String polylineCoordsJson; 

    @Column(columnDefinition = "LONGTEXT")
    private String legCoordsJson;
    
    @Column(columnDefinition = "LONGTEXT")
    private String puntosJson;
    
    private String totalDistance;
    
    private String totalDuration;

    private Long gasRadius;
    
    private String lang;

    @CreationTimestamp
    private Instant createdAt;

    public SharedRoute() {}

	public SharedRoute(String token, String polylineCoordsJson, String legCoordsJson, String puntosJson,
			String totalDistance, String totalDuration, Long gasRadius, String lang) {
		super();
		this.token = token;
		this.polylineCoordsJson = polylineCoordsJson;
		this.legCoordsJson = legCoordsJson;
		this.puntosJson = puntosJson;
		this.totalDistance = totalDistance;
		this.totalDuration = totalDuration;
		this.gasRadius = gasRadius;
		this.lang = lang;
	}

	public String getToken() {
		return token;
	}

	public void setToken(String token) {
		this.token = token;
	}

	public String getPolylineCoordsJson() {
		return polylineCoordsJson;
	}

	public void setPolylineCoordsJson(String polylineCoordsJson) {
		this.polylineCoordsJson = polylineCoordsJson;
	}

	public String getLegCoordsJson() {
		return legCoordsJson;
	}

	public void setLegCoordsJson(String legCoordsJson) {
		this.legCoordsJson = legCoordsJson;
	}

	public Long getGasRadius() {
		return gasRadius;
	}

	public void setGasRadius(Long gasRadius) {
		this.gasRadius = gasRadius;
	}

	public String getLang() {
		return lang;
	}

	public void setLang(String lang) {
		this.lang = lang;
	}

	public String getTotalDistance() {
		return totalDistance;
	}

	public void setTotalDistance(String totalDistance) {
		this.totalDistance = totalDistance;
	}

	public String getTotalDuration() {
		return totalDuration;
	}

	public void setTotalDuration(String totalDuration) {
		this.totalDuration = totalDuration;
	}

	public String getPuntosJson() {
		return puntosJson;
	}

	public void setPuntosJson(String puntosJson) {
		this.puntosJson = puntosJson;
	}

}
