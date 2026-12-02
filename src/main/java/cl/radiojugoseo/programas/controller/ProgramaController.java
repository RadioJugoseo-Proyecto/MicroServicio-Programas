package cl.radiojugoseo.programas.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cl.radiojugoseo.programas.dto.ContenidoProgramaRequest;
import cl.radiojugoseo.programas.dto.ProgramaRequest;
import cl.radiojugoseo.programas.dto.ProgramaResponse;
import cl.radiojugoseo.programas.service.ProgramaService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/programas")
public class ProgramaController {

    private final ProgramaService programaService;

    public ProgramaController(ProgramaService programaService) {
        this.programaService = programaService;
    }

    @GetMapping
    public List<ProgramaResponse> listar() {
        return programaService.listar();
    }

    @GetMapping("/ahora")
    public List<ProgramaResponse> alAire() {
        return programaService.alAire();
    }

    @GetMapping("/{id}")
    public ProgramaResponse obtener(@PathVariable Long id) {
        return programaService.obtener(id);
    }

    // Solo Administrador: CRUD completo.
    @PostMapping
    public ResponseEntity<ProgramaResponse> crear(
            @Valid @RequestBody ProgramaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(programaService.crear(request));
    }

    @PutMapping("/{id}")
    public ProgramaResponse actualizar(
            @PathVariable Long id, @Valid @RequestBody ProgramaRequest request) {
        return programaService.actualizar(id, request);
    }

    // Locutor asignado (o Administrador): solo contenido editorial.
    @PutMapping("/{id}/contenido")
    public ProgramaResponse actualizarContenido(
            @PathVariable Long id,
            @Valid @RequestBody ContenidoProgramaRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return programaService.actualizarContenido(
                id, request, jwt.getSubject(), jwt.getClaimAsString("rol"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        programaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
