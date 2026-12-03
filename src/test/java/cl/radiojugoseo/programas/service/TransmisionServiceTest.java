package cl.radiojugoseo.programas.service;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.dao.DataIntegrityViolationException;

import cl.radiojugoseo.programas.entity.EstadoTransmision;
import cl.radiojugoseo.programas.entity.Programa;
import cl.radiojugoseo.programas.entity.ProgramaHorario;
import cl.radiojugoseo.programas.entity.Transmision;
import cl.radiojugoseo.programas.exception.RecursoNoEncontradoException;
import cl.radiojugoseo.programas.exception.ReglaNegocioException;
import cl.radiojugoseo.programas.repository.ProgramaRepository;
import cl.radiojugoseo.programas.repository.TransmisionRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TransmisionServiceTest {
    private ProgramaRepository programas;
    private TransmisionRepository transmisiones;
    private TransmisionService servicio;
    private Programa programa;
    private Transmision transmision;

    @BeforeEach
    void preparar() {
        programas = mock(ProgramaRepository.class);
        transmisiones = mock(TransmisionRepository.class);
        // Factor 1 para controlar el tiempo sin esperar ni depender de la simulacion rapida.
        servicio = new TransmisionService(transmisiones, programas, 1L, 50, "UTC");
        programa = new Programa();
        programa.setId(3L);
        programa.setNombre("Krrete Radial");
        programa.setLocutorId(6L);
        programa.setDiaSemana(DayOfWeek.MONDAY);
        programa.setHoraInicio(LocalTime.of(17, 0));
        programa.setHoraFin(LocalTime.of(19, 0));
        transmision = new Transmision();
        transmision.setId(10L);
        transmision.setPrograma(programa);
        transmision.setEstado(EstadoTransmision.EN_VIVO);
        transmision.setFechaInicio(Instant.now().minusSeconds(60));
        transmision.setOyentesActuales(55);
        transmision.setOyentesPico(65);
        transmision.setIniciadaPor(6L);
        when(programas.findById(3L)).thenReturn(Optional.of(programa));
        when(transmisiones.buscarConPrograma(10L)).thenReturn(Optional.of(transmision));
        when(transmisiones.saveAndFlush(any(Transmision.class))).thenAnswer(inv -> {
            Transmision t = inv.getArgument(0);
            t.setId(11L);
            return t;
        });
    }

    @Test
    void locutorAsignadoIniciaTransmision() {
        assertNotNull(servicio.iniciar(3L, "6", "Locutor"));
        var captor = org.mockito.ArgumentCaptor.forClass(Transmision.class);
        verify(transmisiones).saveAndFlush(captor.capture());
        Transmision t = captor.getValue();
        assertEquals(EstadoTransmision.EN_VIVO, t.getEstado());
        assertEquals(6L, t.getIniciadaPor());
        assertSame(programa, t.getPrograma());
        assertNotNull(t.getFechaInicio());
        assertNull(t.getFechaFin());
        assertTrue(t.getOyentesActuales() >= 50 && t.getOyentesActuales() < 100);
        assertEquals(t.getOyentesActuales(), t.getOyentesPico());
    }

    @Test
    void locutorAjenoNoPuedeIniciar() {
        assertThrows(AccessDeniedException.class, () -> servicio.iniciar(3L, "3", "Locutor"));        verify(transmisiones, never()).saveAndFlush(any());
    }

    @Test
    void locutorNoPuedeIniciarProgramaSinAsignar() {
        programa.setLocutorId(null);
        assertThrows(AccessDeniedException.class, () -> servicio.iniciar(3L, "6", "Locutor"));        verify(transmisiones, never()).saveAndFlush(any());
    }

    @Test
    void administradorPuedeIniciarSinAsignacion() {
        programa.setLocutorId(null);
        assertNotNull(servicio.iniciar(3L, "5", "Administrador"));
        verify(transmisiones).saveAndFlush(any(Transmision.class));
    }

    @Test
    void programaInactivoNoPuedeTransmitirse() {
        programa.setActivo(false);
        assertThrows(ReglaNegocioException.class, () -> servicio.iniciar(3L, "6", "Locutor"));        verify(transmisiones, never()).saveAndFlush(any());
    }

    @Test
    void noPermiteDosTransmisionesActivasDelMismoPrograma() {
        when(transmisiones.existsByProgramaIdAndEstado(3L, EstadoTransmision.EN_VIVO)).thenReturn(true);
        assertThrows(ReglaNegocioException.class, () -> servicio.iniciar(3L, "6", "Locutor"));        verify(transmisiones, never()).saveAndFlush(any());
    }

    @Test
    void noPermiteIniciarSiOtroProgramaEstaAlAire() {
        when(transmisiones.existsByEstado(EstadoTransmision.EN_VIVO)).thenReturn(true);
        assertThrows(ReglaNegocioException.class, () -> servicio.iniciar(3L, "6", "Locutor"));
        verify(transmisiones, never()).saveAndFlush(any());
    }

    @Test
    void conflictoConcurrenteDelIndiceSeTraduceAReglaDeNegocio() {
        when(transmisiones.saveAndFlush(any(Transmision.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate key uq_transmision_en_vivo"));
        assertThrows(ReglaNegocioException.class, () -> servicio.iniciar(3L, "6", "Locutor"));
    }

    @Test
    void otrosErroresDeIntegridadNoSeOcultan() {
        when(transmisiones.saveAndFlush(any(Transmision.class)))
                .thenThrow(new DataIntegrityViolationException("Otro error de integridad"));
        assertThrows(DataIntegrityViolationException.class, () -> servicio.iniciar(3L, "6", "Locutor"));
    }

    @Test
    void programaInexistenteNoPuedeTransmitirse() {
        assertThrows(RecursoNoEncontradoException.class, () -> servicio.iniciar(99L, "6", "Locutor"));
    }

    @Test
    void locutorAsignadoFinalizaSuTransmision() {
        assertNotNull(servicio.finalizar(10L, "6", "Locutor"));
        assertEquals(EstadoTransmision.FINALIZADA, transmision.getEstado());
        assertNotNull(transmision.getFechaFin());
        assertEquals(0, transmision.getOyentesActuales());
        assertEquals(65, transmision.getOyentesPico());
    }

    @Test
    void locutorAjenoNoPuedeFinalizar() {
        assertThrows(AccessDeniedException.class, () -> servicio.finalizar(10L, "3", "Locutor"));
        assertEquals(EstadoTransmision.EN_VIVO, transmision.getEstado());
        assertNull(transmision.getFechaFin());
    }

    @Test
    void administradorPuedeFinalizar() {
        servicio.finalizar(10L, "5", "Administrador");
        assertEquals(EstadoTransmision.FINALIZADA, transmision.getEstado());
    }

    @Test
    void noFinalizarDosVeces() {
        transmision.setEstado(EstadoTransmision.FINALIZADA);
        assertThrows(ReglaNegocioException.class, () -> servicio.finalizar(10L, "6", "Locutor"));
    }

    @Test
    void transmisionInexistenteGeneraExcepcion() {
        assertThrows(RecursoNoEncontradoException.class, () -> servicio.obtener(99L));
    }

    @Test
    void listarTransmisionesPorEstado() {
        when(transmisiones.listarPorEstadoConPrograma(EstadoTransmision.EN_VIVO)).thenReturn(List.of(transmision));
        assertEquals(1, servicio.listar(EstadoTransmision.EN_VIVO).size());
        verify(transmisiones).listarPorEstadoConPrograma(EstadoTransmision.EN_VIVO);
        verify(transmisiones, never()).listarConPrograma();
    }

    @Test
    void listarTodasLasTransmisiones() {
        when(transmisiones.listarConPrograma()).thenReturn(List.of(transmision));
        assertEquals(1, servicio.listar(null).size());
        verify(transmisiones).listarConPrograma();
    }

    @Test
    void simulacionFinalizaAlCompletarDuracion() {
        transmision.setFechaInicio(Instant.now().minusSeconds(8 * 3600));
        when(transmisiones.listarPorEstadoConPrograma(EstadoTransmision.EN_VIVO)).thenReturn(List.of(transmision));
        servicio.avanzarSimulacion();
        assertEquals(EstadoTransmision.FINALIZADA, transmision.getEstado());
        assertEquals(0, transmision.getOyentesActuales());
        assertNotNull(transmision.getFechaFin());
    }

    @Test
    void simulacionMantieneOyentesNoNegativosYActualizaPico() {
        transmision.setOyentesActuales(0);
        when(transmisiones.listarPorEstadoConPrograma(EstadoTransmision.EN_VIVO)).thenReturn(List.of(transmision));
        servicio.avanzarSimulacion();
        assertEquals(EstadoTransmision.EN_VIVO, transmision.getEstado());
        assertTrue(transmision.getOyentesActuales() >= 0);
        assertTrue(transmision.getOyentesPico() >= 65);
        assertTrue(transmision.getOyentesPico() >= transmision.getOyentesActuales());
    }

    @Test
    void calculaDuracionDeHorarioQueCruzaMedianocheDesdeDiaSiguiente() {
        programa.agregarHorario(new ProgramaHorario(DayOfWeek.MONDAY,
                LocalTime.of(22, 0), LocalTime.of(1, 0)));
        // Martes a medianoche: corresponde al horario del lunes de 22 a 01.
        transmision.setFechaInicio(Instant.parse("2026-01-06T00:00:00Z"));
        transmision.setFechaFin(Instant.parse("2026-01-06T00:30:00Z"));
        transmision.setEstado(EstadoTransmision.FINALIZADA);
        var respuesta = servicio.obtener(10L);
        assertEquals(180L, respuesta.duracionProgramaMinutos());
        assertEquals(30L, respuesta.minutoSimulado());
        assertEquals(16, respuesta.progresoPorcentaje());
    }
}
