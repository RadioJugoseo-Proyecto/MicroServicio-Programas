package cl.radiojugoseo.programas.service;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import cl.radiojugoseo.programas.dto.ContenidoProgramaRequest;
import cl.radiojugoseo.programas.dto.HorarioRequest;
import cl.radiojugoseo.programas.dto.ProgramaRequest;
import cl.radiojugoseo.programas.entity.Programa;
import cl.radiojugoseo.programas.entity.ProgramaHorario;
import cl.radiojugoseo.programas.exception.RecursoNoEncontradoException;
import cl.radiojugoseo.programas.exception.ReglaNegocioException;
import cl.radiojugoseo.programas.repository.ProgramaRepository;
import cl.radiojugoseo.programas.repository.TransmisionRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProgramaServiceTest {
    private ProgramaRepository programas;
    private TransmisionRepository transmisiones;
    private ProgramaService servicio;
    private Programa programa;

    @BeforeEach
    void preparar() {
        programas = mock(ProgramaRepository.class);
        transmisiones = mock(TransmisionRepository.class);
        servicio = new ProgramaService(programas, transmisiones, "America/Santiago");
        programa = new Programa();
        programa.setId(3L);
        programa.setNombre("Krrete Radial");
        programa.setDescripcion("Descripcion original");
        programa.setLocutorId(6L);
        programa.setDiaSemana(DayOfWeek.MONDAY);
        programa.setHoraInicio(LocalTime.of(17, 0));
        programa.setHoraFin(LocalTime.of(19, 0));
        programa.setSlug("krrete-radial");
        programa.setConductor("NikoOnfire");
        programa.setImagen("original.png");
        programa.setParrafos(List.of("Parrafo original"));
        programa.setCaracteristicas(List.of("Caracteristica original"));
        programa.agregarHorario(new ProgramaHorario(DayOfWeek.MONDAY,
                LocalTime.of(17, 0), LocalTime.of(19, 0)));
        programa.agregarHorario(new ProgramaHorario(DayOfWeek.TUESDAY,
                LocalTime.of(17, 0), LocalTime.of(19, 0)));
        when(programas.findById(3L)).thenReturn(Optional.of(programa));
        when(programas.saveAndFlush(any(Programa.class))).thenAnswer(inv -> {
            Programa p = inv.getArgument(0);
            if (p.getId() == null) p.setId(9L);
            return p;
        });
    }

    private HorarioRequest horario(DayOfWeek dia, int inicio, int fin) {
        return new HorarioRequest(dia, LocalTime.of(inicio, 0), LocalTime.of(fin, 0));
    }

    private ProgramaRequest solicitud(String slug, List<HorarioRequest> horarios) {
        return new ProgramaRequest("Programa actualizado", "Nueva descripcion", 6L,
                DayOfWeek.MONDAY, LocalTime.of(17, 0), LocalTime.of(19, 0), true,
                slug, null, null, null, null, null, horarios);
    }

    private ContenidoProgramaRequest contenido() {
        // Mock del DTO: se comprueban los valores usados por la logica de negocio.
        ContenidoProgramaRequest r = mock(ContenidoProgramaRequest.class);
        when(r.descripcion()).thenReturn("Nueva descripcion");
        when(r.imagen()).thenReturn("nueva.png");
        when(r.parrafos()).thenReturn(List.of("Nuevo parrafo"));
        when(r.caracteristicas()).thenReturn(List.of("Nueva caracteristica"));
        return r;
    }

    @Test
    void crearProgramaConVariosHorarios() {
        var r = solicitud("nuevo-programa", List.of(horario(DayOfWeek.TUESDAY, 20, 22),
                horario(DayOfWeek.MONDAY, 17, 19)));
        assertNotNull(servicio.crear(r));
        var captor = org.mockito.ArgumentCaptor.forClass(Programa.class);
        verify(programas).saveAndFlush(captor.capture());
        Programa creado = captor.getValue();
        assertEquals(2, creado.getHorarios().size());
        assertEquals(DayOfWeek.MONDAY, creado.getDiaSemana());
        assertEquals(6L, creado.getLocutorId());
        assertEquals("nuevo-programa", creado.getSlug());
    }

    @Test
    void rechazarSlugDuplicado() {
        when(programas.existsBySlug("duplicado")).thenReturn(true);
        assertThrows(ReglaNegocioException.class,
                () -> servicio.crear(solicitud("duplicado", null)));
        verify(programas, never()).saveAndFlush(any());
    }

    @Test
    void rechazarHorariosDuplicados() {
        var h = horario(DayOfWeek.MONDAY, 17, 19);
        assertThrows(ReglaNegocioException.class,
                () -> servicio.crear(solicitud("nuevo", List.of(h, h))));
        verify(programas, never()).saveAndFlush(any());
    }

    @Test
    void rechazarHorarioConInicioIgualAFin() {
        var r = solicitud("nuevo", List.of(horario(DayOfWeek.MONDAY, 17, 17)));
        assertFalse(r.isHorarioValido());
        assertThrows(ReglaNegocioException.class, () -> servicio.crear(r));
    }

    @Test
    void aceptarHorarioQueCruzaMedianoche() {
        var r = solicitud("nuevo", List.of(horario(DayOfWeek.FRIDAY, 22, 1)));
        assertTrue(r.isHorarioValido());
        assertNotNull(servicio.crear(r));
    }

    @Test
    void actualizarConContratoLegadoConservaContenidoYHorarios() {
        servicio.actualizar(3L, solicitud(null, null));
        assertEquals("Programa actualizado", programa.getNombre());
        assertEquals("original.png", programa.getImagen());
        assertEquals("krrete-radial", programa.getSlug());
        assertEquals(List.of("Parrafo original"), programa.getParrafos());
        assertEquals(2, programa.getHorarios().size());
    }

    @Test
    void actualizarHorariosReutilizaExistentesYRetiraLosEliminados() {
        ProgramaHorario anterior = programa.getHorarios().get(0);
        servicio.actualizar(3L, solicitud(null, List.of(
                horario(DayOfWeek.MONDAY, 17, 20), horario(DayOfWeek.FRIDAY, 22, 1))));
        assertEquals(2, programa.getHorarios().size());
        assertTrue(programa.getHorarios().contains(anterior));
        assertEquals(LocalTime.of(20, 0), anterior.getHoraFin());
        assertTrue(programa.getHorarios().stream().noneMatch(h -> h.getDiaSemana() == DayOfWeek.TUESDAY));
    }

    @Test
    void locutorAsignadoEditaSoloContenidoEditorial() {
        servicio.actualizarContenido(3L, contenido(), "6", "Locutor");
        assertEquals("Nueva descripcion", programa.getDescripcion());
        assertEquals("nueva.png", programa.getImagen());
        assertEquals(List.of("Nuevo parrafo"), programa.getParrafos());
        assertEquals(List.of("Nueva caracteristica"), programa.getCaracteristicas());
        assertEquals("Krrete Radial", programa.getNombre());
        assertEquals("NikoOnfire", programa.getConductor());
        assertEquals(6L, programa.getLocutorId());
        assertEquals(2, programa.getHorarios().size());
        verify(programas).saveAndFlush(programa);
    }

    @Test
    void locutorAjenoNoPuedeEditarContenido() {
        assertThrows(AccessDeniedException.class,
                () -> servicio.actualizarContenido(3L, contenido(), "3", "Locutor"));
        assertEquals("Descripcion original", programa.getDescripcion());
        verify(programas, never()).saveAndFlush(any());
    }

    @Test
    void locutorNoPuedeEditarProgramaSinAsignacion() {
        programa.setLocutorId(null);
        assertThrows(AccessDeniedException.class,
                () -> servicio.actualizarContenido(3L, contenido(), "6", "Locutor"));
        verify(programas, never()).saveAndFlush(any());
    }

    @Test
    void administradorPuedeEditarContenidoSinAsignacion() {
        programa.setLocutorId(null);
        servicio.actualizarContenido(3L, contenido(), "5", "Administrador");
        assertEquals("Nueva descripcion", programa.getDescripcion());
        assertNull(programa.getLocutorId());
    }

    @Test
    void clienteNoPuedeEditarContenido() {
        assertThrows(AccessDeniedException.class,
                () -> servicio.actualizarContenido(3L, contenido(), "6", "Cliente"));
        verify(programas, never()).saveAndFlush(any());
    }

    @Test
    void programaInexistenteGeneraExcepcion() {
        assertThrows(RecursoNoEncontradoException.class, () -> servicio.obtener(99L));
    }

    @Test
    void noEliminarProgramaConTransmisiones() {
        when(transmisiones.existsByProgramaId(3L)).thenReturn(true);
        assertThrows(ReglaNegocioException.class, () -> servicio.eliminar(3L));
        verify(programas, never()).delete(any());
    }

    @Test
    void eliminarProgramaSinTransmisiones() {
        servicio.eliminar(3L);
        verify(programas).delete(programa);
    }

    @Test
    void alAireIncluyeHorarioActualYExcluyeInactivos() {
        var ahora = ZonedDateTime.now(ZoneId.of("America/Santiago"));
        var inicio = ahora.minusMinutes(30);
        var fin = ahora.plusMinutes(30);
        programa.getHorarios().clear();
        programa.agregarHorario(new ProgramaHorario(inicio.getDayOfWeek(),
                inicio.toLocalTime(), fin.toLocalTime()));
        Programa inactivo = new Programa();
        inactivo.setId(4L);
        inactivo.setActivo(false);
        inactivo.agregarHorario(new ProgramaHorario(inicio.getDayOfWeek(),
                inicio.toLocalTime(), fin.toLocalTime()));
        when(programas.findAll()).thenReturn(List.of(inactivo, programa));
        assertEquals(1, servicio.alAire().size());
    }
}
