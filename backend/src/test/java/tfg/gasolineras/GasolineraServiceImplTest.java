package tfg.gasolineras;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import tfg.domain.dto.maps.routes.Coords;
import tfg.entity.gasolinera.Brand;
import tfg.entity.gasolinera.Gasolinera;
import tfg.entity.gasolinera.Municipio;
import tfg.enums.BrandEnum;
import tfg.repository.BrandRepository;
import tfg.repository.GasolineraRepository;
import tfg.service.gasolineras.GasolineraServiceImpl;
import tfg.service.gasolineras.MunicipioService;
import tfg.service.maps.geocode.GeocodeService;
import tfg.service.quota.DailyQuota;

@ExtendWith(MockitoExtension.class)
public class GasolineraServiceImplTest {

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private MunicipioService municipioService;

    @Mock
    private GeocodeService geocodeService;

    @Mock
    private GasolineraRepository gasolineraRepository;

    @Mock
    private BrandRepository brandRepository;

    @Mock
    private DailyQuota dailyQuota;

    @InjectMocks
    private GasolineraServiceImpl service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "self", service);
    }

    @Test
    void getGasolineraForId_success_returnsGasolinera() {
        Gasolinera gas = new Gasolinera();
        gas.setIdEstacion(1L);
        gas.setMarca("Repsol");

        when(restTemplate.getForObject(anyString(), eq(Gasolinera.class))).thenReturn(gas);

        Optional<Gasolinera> result = service.getGasolineraForId(1L);

        assertTrue(result.isPresent());
        assertEquals("Repsol", result.get().getMarca());
    }

    @Test
    void getGasolineraForId_notFound_returnsEmpty() {
        when(restTemplate.getForObject(anyString(), eq(Gasolinera.class)))
                .thenThrow(HttpClientErrorException.NotFound.class);

        Optional<Gasolinera> result = service.getGasolineraForId(999L);

        assertTrue(result.isEmpty());
    }

    @Test
    void getGasolinerasForMunicipio_found_returnsList() {
        Municipio mun = new Municipio();
        mun.setIdMunicipio(10L);
        mun.setNombreMunicipio("Madrid");

        when(municipioService.getMunicipioFromString("Madrid")).thenReturn(Optional.of(mun));

        Gasolinera g1 = new Gasolinera();
        g1.setMarca("Repsol");
        Gasolinera g2 = new Gasolinera();
        g2.setMarca("Cepsa");

        when(restTemplate.getForObject(anyString(), eq(Gasolinera[].class)))
                .thenReturn(new Gasolinera[]{g1, g2});

        List<Gasolinera> result = service.getGasolinerasForMunicipio("Madrid");

        assertEquals(2, result.size());
        assertTrue(result.stream().anyMatch(g -> g.getMarca().equals("Repsol")));
    }

    @Test
    void getGasolinerasForMunicipio_notFoundMunicipio_returnsEmpty() {
        when(municipioService.getMunicipioFromString("Unknown")).thenReturn(Optional.empty());

        List<Gasolinera> result = service.getGasolinerasForMunicipio("Unknown");

        assertTrue(result.isEmpty());
    }

    @Test
    void getGasolinerasInRadiusCoords_success_returnsList() {
        Gasolinera g = new Gasolinera();
        g.setMarca("Repsol");

        when(restTemplate.getForObject(anyString(), eq(Gasolinera[].class)))
                .thenReturn(new Gasolinera[]{g});

        List<Gasolinera> result = service.getGasolinerasInRadiusCoords(40.0, -3.0, 10L);

        assertEquals(1, result.size());
        assertEquals("Repsol", result.get(0).getMarca());
    }

    @Test
    void getGasolinerasInRadiusCoords_invalidRadius_returnsEmpty() {
        List<Gasolinera> result = service.getGasolinerasInRadiusCoords(40.0, -3.0, 0L);

        assertTrue(result.isEmpty());
    }

    @Test
    void getGasolinerasInRadiusCoords_notFound_returnsEmpty() {
        when(restTemplate.getForObject(anyString(), eq(Gasolinera[].class)))
                .thenThrow(HttpClientErrorException.NotFound.class);

        List<Gasolinera> result = service.getGasolinerasInRadiusCoords(40.0, -3.0, 10L);

        assertTrue(result.isEmpty());
    }

    @Test
    void getGasolinerasInRadiusOfAll_apiFails_returnsStationsFoundSoFar() {
        Gasolinera g = new Gasolinera();
        g.setMarca("Repsol");
        when(restTemplate.getForObject(anyString(), eq(Gasolinera[].class)))
                .thenReturn(new Gasolinera[]{g})
                .thenThrow(new ResourceAccessException("timeout"));

        Coords point = new Coords(40.0, -3.0);
        List<Gasolinera> result = service.getGasolinerasInRadiusOfAll(List.of(point, point, point), 10L);

        assertEquals(List.of(g), result);
        verify(restTemplate, times(2)).getForObject(anyString(), eq(Gasolinera[].class));
    }

    @Test
    void getGasolinerasInRadiusAddress_success_returnsList() {
        // Preparar los datos
        String input = "place_id:ChIJPxiTeQLQQw0RVaOLHLpmYV0";
        String cleanId = "ChIJPxiTeQLQQw0RVaOLHLpmYV0";
        Coords coords = new Coords(40.0, -3.0);
        
        Gasolinera g = new Gasolinera();
        g.setMarca("Repsol");
        when(geocodeService.getCoordinatesFromPlaceId(cleanId))
                .thenReturn(Optional.of(coords));

        when(restTemplate.getForObject(anyString(), eq(Gasolinera[].class)))
                .thenReturn(new Gasolinera[]{g});

        // Ejecución
        List<Gasolinera> result = service.getGasolinerasInRadiusPlace(input, 10L);

        // Verificación
        assertEquals(1, result.size(), "Debería haber devuelto 1 gasolinera");
        assertEquals("Repsol", result.get(0).getMarca());
        
        // Verificamos que se llamó al método correcto del geocoder
        verify(geocodeService).getCoordinatesFromPlaceId(cleanId);
    }
    
    @Test
    void getMarcasFromAllGasolineras_returnsEnumBrandsSorted() {
        List<String> marcas = service.getMarcasFromAllGasolineras();

        // Verifica que el tamaño coincide con el enum
        assertEquals(BrandEnum.values().length, marcas.size());

        // Verifica que contenga algunas marcas conocidas
        assertTrue(marcas.contains("Repsol"));
        assertTrue(marcas.contains("Cepsa"));

        // Verifica que esté ordenado alfabéticamente
        List<String> sorted = marcas.stream().sorted().toList();
        assertEquals(sorted, marcas);
    }
    



}
