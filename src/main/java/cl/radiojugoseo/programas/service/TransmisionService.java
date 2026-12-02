package cl.radiojugoseo.programas.service;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Random;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.radiojugoseo.programas.dto.TransmisionResponse;
import cl.radiojugoseo.programas.entity.EstadoTransmision;
import cl.radiojugoseo.programas.entity.Programa;
import cl.radiojugoseo.programas.entity.ProgramaHorario;
import cl.radiojugoseo.programas.entity.Transmision;
import cl.radiojugoseo.programas.exception.RecursoNoEncontradoException;
import cl.radiojugoseo.programas.exception.ReglaNegocioException;
import cl.radiojugoseo.programas.repository.ProgramaRepository;
import cl.radiojugoseo.programas.repository.TransmisionRepository;

/** Simulación de emisiones; admite programas que cruzan medianoche. */
@Service
public class TransmisionService {

    private final TransmisionRepository transmisionRepository;
    private final ProgramaRepository programaRepository;
    private final long factorVelocidad;
    private final int oyentesBase;
    private final ZoneId zona;
    private final Random random = new Random();

    public TransmisionService(
            TransmisionRepository transmisionRepository,
            ProgramaRepository programaRepository,
            @Value("${jugoseo.simulacion.factor-velocidad:60}") long factorVelocidad,
            @Value("${jugoseo.simulacion.oyentes-base:50}") int oyentesBase,
            @Value("${jugoseo.zona-horaria:America/Santiago}") String zona) {
        this.transmisionRepository = transmisionRepository;
        this.programaRepository = programaRepository;
        this.factorVelocidad = Math.max(1, factorVelocidad);
        this.oyentesBase = Math.max(1, oyentesBase);
        this.zona = ZoneId.of(zona);
    }

    @Transactional
    public TransmisionResponse iniciar(Long programaId, String usuarioId, String rol) {
        Programa programa = programaRepository.findById(programaId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe un programa con id " + programaId));

        Long idUsuario = Long.valueOf(usuarioId);

        // Un locutor necesita estar asignado explícitamente a este programa.
        if ("Locutor".equals(rol)
                && !idUsuario.equals(programa.getLocutorId())) {
            throw new AccessDeniedException(
                    "Solo el locutor asignado puede transmitir este programa.");
        }

        if (!programa.isActivo()) {
            throw new ReglaNegocioException("El programa está inactivo.");
        }

        if (transmisionRepository.existsByProgramaIdAndEstado(
                programaId, EstadoTransmision.EN_VIVO)) {
            throw new ReglaNegocioException(
                    "El programa ya se está transmitiendo en vivo.");
        }

        if (transmisionRepository.existsByEstado(EstadoTransmision.EN_VIVO)) {
            throw new ReglaNegocioException("Ya hay otro programa al aire.");
        }

        int inicial = oyentesBase + random.nextInt(oyentesBase);

        Transmision t = new Transmision();
        t.setPrograma(programa);
        t.setEstado(EstadoTransmision.EN_VIVO);
        t.setFechaInicio(Instant.now());
        t.setOyentesActuales(inicial);
        t.setOyentesPico(inicial);
        t.setIniciadaPor(idUsuario);

        // El indice UNIQUE de MySQL evita dos altas concurrentes, incluso entre instancias.
        try {
            return aResponse(transmisionRepository.saveAndFlush(t));
        } catch (DataIntegrityViolationException ex) {
            for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
                if (causa.getMessage() != null && causa.getMessage().contains("uq_transmision_en_vivo")) {
                    throw new ReglaNegocioException("Ya hay otro programa al aire.");
                }
            }
            throw ex;
        }
    }

    @Transactional
    public TransmisionResponse finalizar(Long id, String usuarioId, String rol) {
        Transmision t = buscar(id);

        // Impedir que un locutor finalice transmisiones ajenas.
        if (!"Administrador".equals(rol)) {
            boolean esLocutorAsignado = "Locutor".equals(rol)
                    && t.getPrograma().getLocutorId() != null
                    && t.getPrograma().getLocutorId().toString().equals(usuarioId);
            if (!esLocutorAsignado) {
                throw new AccessDeniedException(
                        "Solo el locutor asignado puede finalizar esta transmision.");
            }
        }

        if (t.getEstado() != EstadoTransmision.EN_VIVO) {
            throw new ReglaNegocioException("La transmisión ya está finalizada.");
        }

        cerrar(t);
        return aResponse(t);
    }

    @Transactional(readOnly = true)
    public List<TransmisionResponse> listar(EstadoTransmision estado) {
        List<Transmision> lista = (estado == null)
                ? transmisionRepository.listarConPrograma()
                : transmisionRepository.listarPorEstadoConPrograma(estado);
        return lista.stream().map(this::aResponse).toList();
    }

    @Transactional(readOnly = true)
    public TransmisionResponse obtener(Long id) {
        return aResponse(buscar(id));
    }

    @Transactional
    public void avanzarSimulacion() {
        List<Transmision> enVivo = transmisionRepository
                .listarPorEstadoConPrograma(EstadoTransmision.EN_VIVO);

        for (Transmision t : enVivo) {
            if (progreso(t) >= 100) {
                cerrar(t);
                continue;
            }

            int delta = (int) Math.round(random.nextGaussian() * 4);
            int nuevos = Math.max(0, t.getOyentesActuales() + delta);
            t.setOyentesActuales(nuevos);
            t.setOyentesPico(Math.max(t.getOyentesPico(), nuevos));
        }
    }

    private void cerrar(Transmision t) {
        t.setEstado(EstadoTransmision.FINALIZADA);
        t.setFechaFin(Instant.now());
        t.setOyentesActuales(0);
    }

    private Transmision buscar(Long id) {
        return transmisionRepository.buscarConPrograma(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe una transmisión con id " + id));
    }

    // Duración del horario que corresponde al comienzo de la emisión.
    // Si se inicia fuera de horario (simulación manual), usa el principal.
    private long duracionProgramaMs(Transmision t) {
        Programa p = t.getPrograma();
        ZonedDateTime inicioEmision = t.getFechaInicio().atZone(zona);
        DayOfWeek dia = inicioEmision.getDayOfWeek();
        LocalTime hora = inicioEmision.toLocalTime();

        for (ProgramaHorario h : p.getHorarios()) {
            if (coincideHorario(h, dia, hora)) {
                return diferenciaHorarioMs(h.getHoraInicio(), h.getHoraFin());
            }
        }
        return diferenciaHorarioMs(p.getHoraInicio(), p.getHoraFin());
    }

    private boolean coincideHorario(ProgramaHorario horario,
            DayOfWeek dia, LocalTime hora) {
        LocalTime inicio = horario.getHoraInicio();
        LocalTime fin = horario.getHoraFin();
        DayOfWeek diaHorario = horario.getDiaSemana();

        if (fin.isAfter(inicio)) {
            return diaHorario == dia && !hora.isBefore(inicio) && hora.isBefore(fin);
        }
        if (fin.isBefore(inicio)) {
            return (diaHorario == dia && !hora.isBefore(inicio))
                    || (diaHorario.plus(1) == dia && hora.isBefore(fin));
        }
        return false;
    }

    private long diferenciaHorarioMs(LocalTime inicio, LocalTime fin) {
        if (inicio == null || fin == null) return 1L;
        long ms = Duration.between(inicio, fin).toMillis();
        if (ms < 0) ms += Duration.ofDays(1).toMillis();
        return Math.max(1L, ms);
    }

    private long transcurridoSimuladoMs(Transmision t) {
        Instant fin = t.getFechaFin() != null ? t.getFechaFin() : Instant.now();
        return Duration.between(t.getFechaInicio(), fin).toMillis() * factorVelocidad;
    }

    private int progreso(Transmision t) {
        long pct = transcurridoSimuladoMs(t) * 100 / duracionProgramaMs(t);
        return (int) Math.min(100, pct);
    }

    private TransmisionResponse aResponse(Transmision t) {
        Programa p = t.getPrograma();
        long duracionMs = duracionProgramaMs(t);
        long simMs = Math.min(transcurridoSimuladoMs(t), duracionMs);

        return new TransmisionResponse(
                t.getId(), p.getId(), p.getNombre(),
                t.getEstado(), t.getFechaInicio(), t.getFechaFin(),
                t.getOyentesActuales(), t.getOyentesPico(),
                progreso(t), simMs / 60_000, duracionMs / 60_000);
    }
}
