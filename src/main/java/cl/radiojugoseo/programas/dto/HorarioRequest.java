package cl.radiojugoseo.programas.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

public record HorarioRequest(
        @NotNull(message = "El día de transmisión es obligatorio")
        DayOfWeek diaSemana,

        @NotNull(message = "La hora de inicio es obligatoria")
        LocalTime horaInicio,

        @NotNull(message = "La hora de término es obligatoria")
        LocalTime horaFin) {

    // 22:00 a 01:00 es válido: termina al día siguiente.
    @AssertTrue(message = "La hora de término debe ser distinta de la hora de inicio")
    public boolean isHorarioValido() {
        return horaInicio == null || horaFin == null || !horaInicio.equals(horaFin);
    }
}
