package com.acme.lab.web;

// =============================================================================
// IMPORTS — BLOQUE 1 (CONTROLADOR REST + BEAN VALIDATION)
// =============================================================================
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

// =============================================================================
// IMPORTS — BLOQUE 2 (TEST @WebMvcTest + MockMvc + @MockitoBean + ObjectMapper)
// =============================================================================
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/*
 * =============================================================================
 * PLANTILLA REST CONTROLLER + TEST @WebMvcTest (Spring Boot 3.4+ / Java 17+)
 * =============================================================================
 *
 * Cómo usar este archivo en el examen:
 *   1. Copia el BLOQUE 1 a `src/main/java/.../TuRecursoController.java` (añade `public` a la clase).
 *   2. Copia el BLOQUE 2 a `src/test/java/.../TuRecursoControllerTest.java`.
 *   3. Renombra ruta base `/api/v1/...`, DTOs y servicio según tu enunciado.
 *
 * Reglas clave de diseño en controladores:
 *   - El controlador SOLO traduce HTTP <-> DTO y delega una única vez en el servicio.
 *   - CERO lógica de negocio, CERO acceso directo a repositorios y CERO `if` de dominio.
 *   - Códigos HTTP estándar:
 *       * GET / PUT -> 200 OK
 *       * POST      -> 201 Created (idealmente con cabecera `Location`)
 *       * DELETE    -> 204 No Content (sin cuerpo)
 *       * @Valid    -> 400 Bad Request automático antes de entrar al método
 *
 * Notas de compatibilidad para el examen:
 *   - `@MockitoBean` es el reemplazo oficial en Spring Boot 3.4+. Si el proyecto usa
 *     Spring Boot <= 3.3, sustitúyelo por `@MockBean` (`org.springframework.boot.test.mock.mockito.MockBean`).
 *   - Si el proyecto tiene Spring Security activo y el test devuelve 401/403:
 *       a) Para probar solo el slice web sin filtros de seguridad:
 *          `@AutoConfigureMockMvc(addFilters = false)` en la clase de test.
 *       b) Si debes probar con usuario autenticado:
 *          `@WithMockUser(roles = "ADMIN")` y `.with(csrf())` en POST/PUT/DELETE.
 */

// =============================================================================
// BLOQUE 1: CONTROLADOR REST (delegación única en servicio, sin lógica de negocio)
// =============================================================================

@RestController
@RequestMapping("/api/v1/lab-stations")
class LabStationController {

    private final LabStationService stationService;

    LabStationController(LabStationService stationService) {
        this.stationService = stationService;
    }

    /**
     * GET /api/v1/lab-stations?active=true&minSeats=4 -> 200 OK
     * Demuestra `@RequestParam` opcional (`required = false`) y con valor por defecto.
     */
    @GetMapping
    public ResponseEntity<List<LabStationResponse>> listStations(
            @RequestParam(name = "active", required = false) Boolean active,
            @RequestParam(name = "minSeats", defaultValue = "1") int minSeats) {

        List<LabStationResponse> stations = stationService.findStations(active, minSeats);
        return ResponseEntity.ok(stations);
    }

    /**
     * GET /api/v1/lab-stations/{id} -> 200 OK
     * Demuestra `@PathVariable`. Si no existe, la excepción del servicio la traduce `@RestControllerAdvice`.
     */
    @GetMapping("/{id}")
    public ResponseEntity<LabStationResponse> getStationById(@PathVariable("id") Long id) {
        LabStationResponse station = stationService.findById(id);
        return ResponseEntity.ok(station);
    }

    /**
     * POST /api/v1/lab-stations -> 201 Created + cabecera Location
     * Demuestra `@RequestBody @Valid` y construcción estándar de `Location`.
     * (Alternativa si el enunciado no exige Location: `ResponseEntity.status(HttpStatus.CREATED).body(created)`.)
     */
    @PostMapping
    public ResponseEntity<LabStationResponse> createStation(
            @RequestBody @Valid LabStationRequest request) {

        LabStationResponse created = stationService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    /**
     * PUT /api/v1/lab-stations/{id} -> 200 OK
     * Demuestra combinación de `@PathVariable` y `@RequestBody @Valid`.
     */
    @PutMapping("/{id}")
    public ResponseEntity<LabStationResponse> updateStation(
            @PathVariable("id") Long id,
            @RequestBody @Valid LabStationRequest request) {

        LabStationResponse updated = stationService.update(id, request);
        return ResponseEntity.ok(updated);
    }

    /**
     * DELETE /api/v1/lab-stations/{id} -> 204 No Content
     * Demuestra borrado sin cuerpo de respuesta.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStation(@PathVariable("id") Long id) {
        stationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}

// =============================================================================
// BLOQUE 2: TEST DE SLICE WEB (@WebMvcTest + MockMvc + @MockitoBean + ObjectMapper)
// =============================================================================

@WebMvcTest(controllers = LabStationController.class)
@DisplayName("LabStationController — Pruebas de capa web (@WebMvcTest)")
class LabStationControllerTest {

    private static final String BASE_URL = "/api/v1/lab-stations";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private LabStationService stationService;

    // -------------------------------------------------------------------------
    // GET: 200 OK (con @RequestParam y con @PathVariable)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/v1/lab-stations con query params válidos devuelve 200 OK y lista JSON")
    void shouldListStationsWithQueryParamsAndReturn200() throws Exception {
        // Arrange
        LabStationResponse station = new LabStationResponse(10L, "LAB-A1", "Banco de redes", 8, true);
        when(stationService.findStations(true, 4)).thenReturn(List.of(station));

        // Act & Assert
        mockMvc.perform(get(BASE_URL)
                        .param("active", "true")
                        .param("minSeats", "4")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].code").value("LAB-A1"))
                .andExpect(jsonPath("$[0].seatCapacity").value(8))
                .andExpect(jsonPath("$[0].active").value(true));

        verify(stationService, times(1)).findStations(true, 4);
        verifyNoMoreInteractions(stationService);
    }

    @Test
    @DisplayName("GET /api/v1/lab-stations/{id} devuelve 200 OK con el recurso")
    void shouldGetStationByIdAndReturn200() throws Exception {
        // Arrange
        LabStationResponse station = new LabStationResponse(10L, "LAB-A1", "Banco de redes", 8, true);
        when(stationService.findById(10L)).thenReturn(station);

        // Act & Assert
        mockMvc.perform(get(BASE_URL + "/{id}", 10L)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.code").value("LAB-A1"))
                .andExpect(jsonPath("$.label").value("Banco de redes"));

        verify(stationService, times(1)).findById(10L);
        verifyNoMoreInteractions(stationService);
    }

    // -------------------------------------------------------------------------
    // POST: 201 Created (válido) vs 400 Bad Request (inválido por @Valid)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("POST /api/v1/lab-stations con payload válido devuelve 201 Created y Location")
    void shouldCreateStationAndReturn201WhenRequestIsValid() throws Exception {
        // Arrange
        LabStationRequest validRequest = new LabStationRequest("LAB-B2", "Puesto IoT", 6, true);
        LabStationResponse created = new LabStationResponse(25L, "LAB-B2", "Puesto IoT", 6, true);
        // Nota: al ser `record`, `equals` compara por valor. Si tu DTO es clase normal sin equals(),
        // usa `any(LabStationRequest.class)` en el stubbing y un `ArgumentCaptor` en el verify.
        when(stationService.create(validRequest)).thenReturn(created);

        // Act & Assert
        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(BASE_URL + "/25")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(25))
                .andExpect(jsonPath("$.code").value("LAB-B2"))
                .andExpect(jsonPath("$.label").value("Puesto IoT"))
                .andExpect(jsonPath("$.seatCapacity").value(6));

        verify(stationService, times(1)).create(validRequest);
        verifyNoMoreInteractions(stationService);
    }

    @Test
    @DisplayName("POST /api/v1/lab-stations con payload inválido por @Valid devuelve 400 y no llama al servicio")
    void shouldReturn400WhenCreateRequestFailsBeanValidation() throws Exception {
        // Arrange: incumple @NotBlank en code/label, @Min(1) en seatCapacity y @NotNull en active
        LabStationRequest invalidRequest = new LabStationRequest("   ", "", 0, null);

        // Act & Assert
        mockMvc.perform(post(BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());

        // Clave: si @Valid rechaza el cuerpo, Spring nunca llega a invocar el servicio
        verifyNoInteractions(stationService);
    }

    // -------------------------------------------------------------------------
    // PUT: 200 OK (válido) vs 400 Bad Request (inválido por @Valid)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("PUT /api/v1/lab-stations/{id} con payload válido devuelve 200 OK")
    void shouldUpdateStationAndReturn200WhenRequestIsValid() throws Exception {
        // Arrange
        LabStationRequest updateRequest = new LabStationRequest("LAB-B2", "Puesto IoT renovado", 12, false);
        LabStationResponse updated = new LabStationResponse(25L, "LAB-B2", "Puesto IoT renovado", 12, false);
        when(stationService.update(25L, updateRequest)).thenReturn(updated);

        // Act & Assert
        mockMvc.perform(put(BASE_URL + "/{id}", 25L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(25))
                .andExpect(jsonPath("$.label").value("Puesto IoT renovado"))
                .andExpect(jsonPath("$.seatCapacity").value(12))
                .andExpect(jsonPath("$.active").value(false));

        verify(stationService, times(1)).update(25L, updateRequest);
        verifyNoMoreInteractions(stationService);
    }

    @Test
    @DisplayName("PUT /api/v1/lab-stations/{id} con payload inválido por @Valid devuelve 400 Bad Request")
    void shouldReturn400WhenUpdateRequestFailsBeanValidation() throws Exception {
        // Arrange: supera @Max(64) en seatCapacity y code vacío
        LabStationRequest invalidUpdate = new LabStationRequest("", "Nombre válido", 120, true);

        // Act & Assert
        mockMvc.perform(put(BASE_URL + "/{id}", 25L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidUpdate)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(stationService);
    }

    // -------------------------------------------------------------------------
    // DELETE: 204 No Content
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("DELETE /api/v1/lab-stations/{id} devuelve 204 No Content y delega en el servicio")
    void shouldDeleteStationAndReturn204() throws Exception {
        // Arrange
        doNothing().when(stationService).delete(25L);

        // Act & Assert
        mockMvc.perform(delete(BASE_URL + "/{id}", 25L))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(stationService, times(1)).delete(25L);
        verifyNoMoreInteractions(stationService);
    }
}

// =============================================================================
// TIPOS DE SOPORTE (DTOs CON BEAN VALIDATION + CONTRATO DE SERVICIO)
// En el examen sustitúyelos por los DTOs y el servicio reales de tu proyecto.
// =============================================================================

record LabStationRequest(
        @NotBlank(message = "El código es obligatorio")
        @Size(max = 20, message = "El código no puede superar 20 caracteres")
        String code,

        @NotBlank(message = "La etiqueta descriptiva es obligatoria")
        @Size(max = 80, message = "La etiqueta no puede superar 80 caracteres")
        String label,

        @NotNull(message = "La capacidad es obligatoria")
        @Min(value = 1, message = "Debe tener al menos 1 puesto")
        @Max(value = 64, message = "No puede superar 64 puestos")
        Integer seatCapacity,

        @NotNull(message = "Debe indicarse si está activa")
        Boolean active) {
}

record LabStationResponse(
        Long id,
        String code,
        String label,
        Integer seatCapacity,
        Boolean active) {
}

interface LabStationService {
    List<LabStationResponse> findStations(Boolean active, int minSeats);
    LabStationResponse findById(Long id);
    LabStationResponse create(LabStationRequest request);
    LabStationResponse update(Long id, LabStationRequest request);
    void delete(Long id);
}
