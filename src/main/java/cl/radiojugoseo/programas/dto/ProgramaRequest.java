package cl.radiojugoseo.programas.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProgramaRequest(
        @NotBlank(message = "El nombre del programa es obligatorio")
        @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
        String nombre,

        @Size(max = 500, message = "La descripción no puede superar los 500 caracteres")
        String descripcion,

        Long locutorId,

        // Compatibilidad con el panel administrativo ya integrado.
        DayOfWeek diaSemana,
        LocalTime horaInicio,
        LocalTime horaFin,
        Boolean activo,

        @Size(max = 120)
        @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$",
                 message = "El slug debe contener letras minúsculas, números o guiones")
        String slug,

        @Size(max = 100)
        String conductor,

        @Size(max = 150)
        String imagen,

        @Size(max = 150)
        String horarioDetalle,

        @Size(max = 30)
        List<@NotBlank @Size(max = 4000) String> parrafos,

        @Size(max = 30)
        List<@NotBlank @Size(max = 1000) String> caracteristicas,

        @Size(max = 50)
        List<@Valid HorarioRequest> horarios) {

    @AssertTrue(message = "Ingresa al menos un horario válido")
    public boolean isHorarioValido() {
        if (horarios != null && !horarios.isEmpty()) {
            return horarios.stream().allMatch(h -> h != null
                    && h.diaSemana() != null
                    && h.horaInicio() != null
                    && h.horaFin() != null
                    && !h.horaInicio().equals(h.horaFin()));
        }
        return diaSemana != null && horaInicio != null && horaFin != null
                && !horaInicio.equals(horaFin);
    }
}
