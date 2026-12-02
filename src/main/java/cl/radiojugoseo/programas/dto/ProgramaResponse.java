package cl.radiojugoseo.programas.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

import cl.radiojugoseo.programas.entity.Programa;
import cl.radiojugoseo.programas.entity.ProgramaHorario;

public record ProgramaResponse(
        Long id,
        String nombre,
        String descripcion,
        Long locutorId,
        DayOfWeek diaSemana,
        LocalTime horaInicio,
        LocalTime horaFin,
        boolean activo,
        String slug,
        String conductor,
        String imagen,
        String horarioDetalle,
        List<String> parrafos,
        List<String> caracteristicas,
        List<HorarioResponse> horarios) {

    public static ProgramaResponse desde(Programa p) {
        List<HorarioResponse> horarios = p.getHorarios().stream()
                .sorted(Comparator
                        .comparingInt((ProgramaHorario h) -> h.getDiaSemana().getValue())
                        .thenComparing(ProgramaHorario::getHoraInicio))
                .map(HorarioResponse::desde)
                .toList();

        // Permite leer registros legados mientras se completa la migración.
        if (horarios.isEmpty() && p.getDiaSemana() != null
                && p.getHoraInicio() != null && p.getHoraFin() != null) {
            horarios = List.of(new HorarioResponse(
                    p.getDiaSemana(), p.getHoraInicio(), p.getHoraFin()));
        }

        return new ProgramaResponse(
                p.getId(), p.getNombre(), p.getDescripcion(),
                p.getLocutorId(), p.getDiaSemana(),
                p.getHoraInicio(), p.getHoraFin(), p.isActivo(),
                p.getSlug(), p.getConductor(), p.getImagen(),
                p.getHorarioDetalle(),
                p.getParrafos() == null ? List.of() : List.copyOf(p.getParrafos()),
                p.getCaracteristicas() == null ? List.of() : List.copyOf(p.getCaracteristicas()),
                horarios);
    }
}
