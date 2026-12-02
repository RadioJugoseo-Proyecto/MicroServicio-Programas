package cl.radiojugoseo.programas.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;

import cl.radiojugoseo.programas.entity.ProgramaHorario;

public record HorarioResponse(
        DayOfWeek diaSemana,
        LocalTime horaInicio,
        LocalTime horaFin) {

    public static HorarioResponse desde(ProgramaHorario horario) {
        return new HorarioResponse(
                horario.getDiaSemana(),
                horario.getHoraInicio(),
                horario.getHoraFin());
    }
}
