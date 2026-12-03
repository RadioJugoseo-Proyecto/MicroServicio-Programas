package cl.radiojugoseo.programas.service;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.radiojugoseo.programas.dto.ContenidoProgramaRequest;
import cl.radiojugoseo.programas.dto.HorarioRequest;
import cl.radiojugoseo.programas.dto.ProgramaRequest;
import cl.radiojugoseo.programas.dto.ProgramaResponse;
import cl.radiojugoseo.programas.entity.Programa;
import cl.radiojugoseo.programas.entity.ProgramaHorario;
import cl.radiojugoseo.programas.exception.RecursoNoEncontradoException;
import cl.radiojugoseo.programas.exception.ReglaNegocioException;
import cl.radiojugoseo.programas.repository.ProgramaRepository;
import cl.radiojugoseo.programas.repository.TransmisionRepository;

@Service
public class ProgramaService {

    private final ProgramaRepository programaRepository;
    private final TransmisionRepository transmisionRepository;
    private final ZoneId zona;

    public ProgramaService(
            ProgramaRepository programaRepository,
            TransmisionRepository transmisionRepository,
            @Value("${jugoseo.zona-horaria:America/Santiago}") String zona) {
        this.programaRepository = programaRepository;
        this.transmisionRepository = transmisionRepository;
        this.zona = ZoneId.of(zona);
    }

    @Transactional(readOnly = true)
    public List<ProgramaResponse> listar() {
        return programaRepository.findAll().stream()
                .sorted(Comparator.comparing(Programa::getId))
                .map(ProgramaResponse::desde)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProgramaResponse obtener(Long id) {
        return ProgramaResponse.desde(buscar(id));
    }

    // Incluye emisiones que comenzaron el día anterior y cruzan medianoche.
    @Transactional(readOnly = true)
    public List<ProgramaResponse> alAire() {
        ZonedDateTime ahora = ZonedDateTime.now(zona);
        DayOfWeek hoy = ahora.getDayOfWeek();
        LocalTime hora = ahora.toLocalTime();

        return programaRepository.findAll().stream()
                .filter(Programa::isActivo)
                .filter(p -> estaAlAire(p, hoy, hora))
                .map(ProgramaResponse::desde)
                .toList();
    }

    @Transactional
    public ProgramaResponse crear(ProgramaRequest request) {
        Programa programa = new Programa();
        aplicar(programa, request);
        return ProgramaResponse.desde(programaRepository.saveAndFlush(programa));
    }

    @Transactional
    public ProgramaResponse actualizar(Long id, ProgramaRequest request) {
        Programa programa = buscar(id);
        aplicar(programa, request);
        return ProgramaResponse.desde(programaRepository.saveAndFlush(programa));
    }

    /**
     * Edicion limitada del contenido de una ficha.
     * Un locutor solo puede editar programas expresamente asignados a su ID.
     * No permite cambiar nombre, slug, conductor, horarios, rol ni asignacion.
     */
    @Transactional
    public ProgramaResponse actualizarContenido(
            Long id, ContenidoProgramaRequest request, String usuarioId, String rol) {
        Programa programa = buscar(id);

        if (!"Administrador".equals(rol)) {
            boolean esLocutorAsignado = "Locutor".equals(rol)
                    && programa.getLocutorId() != null
                    && programa.getLocutorId().toString().equals(usuarioId);

            if (!esLocutorAsignado) {
                throw new AccessDeniedException(
                        "Solo el locutor asignado puede editar este contenido.");
            }
        }

        programa.setDescripcion(request.descripcion().trim());
        programa.setImagen(request.imagen().trim());
        programa.setParrafos(request.parrafos());
        programa.setCaracteristicas(request.caracteristicas());

        return ProgramaResponse.desde(programaRepository.saveAndFlush(programa));
    }

    @Transactional
    public void eliminar(Long id) {
        Programa programa = buscar(id);

        if (transmisionRepository.existsByProgramaId(id)) {
            throw new ReglaNegocioException(
                    "El programa tiene transmisiones asociadas; "
                    + "desactívelo en lugar de eliminarlo.");
        }

        programaRepository.delete(programa);
    }

    private void aplicar(Programa p, ProgramaRequest r) {
        // Conservar el contrato anterior del panel de administración.
        p.setNombre(r.nombre().trim());
        p.setDescripcion(r.descripcion());
        p.setLocutorId(r.locutorId());
        if (r.activo() != null) {
            p.setActivo(r.activo());
        }

        // Campos nuevos opcionales: si el cliente antiguo no los envía,
        // una edición no borra las imágenes ni los contenidos existentes.
        if (r.slug() != null && !r.slug().equals(p.getSlug())) {
            if (programaRepository.existsBySlug(r.slug())) {
                throw new ReglaNegocioException("Ya existe un programa con ese slug.");
            }
            p.setSlug(r.slug());
        }
        if (r.conductor() != null) p.setConductor(r.conductor());
        if (r.imagen() != null) p.setImagen(r.imagen());
        if (r.horarioDetalle() != null) p.setHorarioDetalle(r.horarioDetalle());
        if (r.parrafos() != null) p.setParrafos(r.parrafos());
        if (r.caracteristicas() != null) p.setCaracteristicas(r.caracteristicas());

        // El contrato nuevo puede mandar todos los horarios a la vez.
        if (r.horarios() != null && !r.horarios().isEmpty()) {
            sincronizarHorarios(p, r.horarios());
            // Primer horario, en orden semanal, para clientes antiguos.
            ProgramaHorario primero = p.getHorarios().stream()
                    .min(Comparator
                            .comparingInt((ProgramaHorario h) -> h.getDiaSemana().getValue())
                            .thenComparing(ProgramaHorario::getHoraInicio))
                    .orElseThrow();
            p.setDiaSemana(primero.getDiaSemana());
            p.setHoraInicio(primero.getHoraInicio());
            p.setHoraFin(primero.getHoraFin());
        } else if (r.diaSemana() != null && r.horaInicio() != null
                && r.horaFin() != null) {
            actualizarHorarioLegado(p, r.diaSemana(), r.horaInicio(), r.horaFin());
        } else if (p.getHorarios().isEmpty()) {
            throw new ReglaNegocioException("El programa debe tener al menos un horario.");
        }
    }

    // Un PUT del frontend anterior puede cambiar su horario principal,
    // pero debe conservar los demás días del programa.
    private void actualizarHorarioLegado(
            Programa p, DayOfWeek dia, LocalTime inicio, LocalTime fin) {

        if (inicio.equals(fin)) {
            throw new ReglaNegocioException("Las horas de inicio y término deben ser diferentes.");
        }

        if (p.getHorarios().isEmpty()) {
            p.agregarHorario(new ProgramaHorario(dia, inicio, fin));
        } else if (!Objects.equals(p.getDiaSemana(), dia)
                || !Objects.equals(p.getHoraInicio(), inicio)
                || !Objects.equals(p.getHoraFin(), fin)) {

            // Encontrar el horario legado anterior, no eliminar los adicionales.
            ProgramaHorario principal = p.getHorarios().stream()
                    .filter(h -> h.getDiaSemana() == p.getDiaSemana()
                            && Objects.equals(h.getHoraInicio(), p.getHoraInicio()))
                    .findFirst()
                    .orElse(p.getHorarios().get(0));

            boolean repetido = p.getHorarios().stream()
                    .anyMatch(h -> h != principal && h.getDiaSemana() == dia
                            && h.getHoraInicio().equals(inicio));
            if (repetido) {
                throw new ReglaNegocioException("Ya existe ese horario en el programa.");
            }
            principal.setDiaSemana(dia);
            principal.setHoraInicio(inicio);
            principal.setHoraFin(fin);
        }

        p.setDiaSemana(dia);
        p.setHoraInicio(inicio);
        p.setHoraFin(fin);
    }

    // Reutiliza los registros de horarios sin recrearlos cuando solo
    // cambia la descripción: evita conflictos con la restricción UNIQUE.
    private void sincronizarHorarios(Programa p, List<HorarioRequest> nuevos) {
        record Clave(DayOfWeek dia, LocalTime inicio) {}

        Map<Clave, ProgramaHorario> actuales = new HashMap<>();
        for (ProgramaHorario h : p.getHorarios()) {
            actuales.put(new Clave(h.getDiaSemana(), h.getHoraInicio()), h);
        }

        Set<Clave> recibidos = new HashSet<>();
        List<ProgramaHorario> agregar = new ArrayList<>();
        for (HorarioRequest h : nuevos) {
            if (h == null || h.diaSemana() == null || h.horaInicio() == null
                    || h.horaFin() == null || h.horaInicio().equals(h.horaFin())) {
                throw new ReglaNegocioException("Hay un horario inválido.");
            }

            Clave clave = new Clave(h.diaSemana(), h.horaInicio());
            if (!recibidos.add(clave)) {
                throw new ReglaNegocioException("El mismo horario está repetido.");
            }

            ProgramaHorario existente = actuales.remove(clave);
            if (existente != null) {
                existente.setHoraFin(h.horaFin());
            } else {
                agregar.add(new ProgramaHorario(
                        h.diaSemana(), h.horaInicio(), h.horaFin()));
            }
        }

        // Quitar horarios ya no presentes; la relación usa orphanRemoval.
        p.getHorarios().removeIf(actuales::containsValue);
        agregar.forEach(p::agregarHorario);
    }

    private boolean estaAlAire(Programa p, DayOfWeek hoy, LocalTime hora) {
        if (p.getHorarios().isEmpty()) {
            return dentroDeHorario(p.getDiaSemana(), p.getHoraInicio(),
                    p.getHoraFin(), hoy, hora);
        }
        return p.getHorarios().stream()
                .anyMatch(h -> dentroDeHorario(h.getDiaSemana(), h.getHoraInicio(),
                        h.getHoraFin(), hoy, hora));
    }

    private boolean dentroDeHorario(DayOfWeek dia, LocalTime inicio,
            LocalTime fin, DayOfWeek hoy, LocalTime hora) {
        if (dia == null || inicio == null || fin == null) return false;
        if (fin.isAfter(inicio)) {
            return dia == hoy && !hora.isBefore(inicio) && hora.isBefore(fin);
        }
        if (fin.isBefore(inicio)) {
            return (dia == hoy && !hora.isBefore(inicio))
                    || (dia.plus(1) == hoy && hora.isBefore(fin));
        }
        return false;
    }

    private Programa buscar(Long id) {
        return programaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe un programa con id " + id));
    }
}
