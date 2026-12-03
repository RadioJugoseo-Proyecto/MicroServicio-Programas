package cl.radiojugoseo.programas.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Solo datos editoriales: nunca acepta cambios de locutor, horario, nombre o estado. */
public record ContenidoProgramaRequest(
        @NotBlank(message = "La descripcion es obligatoria")
        @Size(max = 500, message = "La descripcion no puede superar 500 caracteres")
        String descripcion,

        @NotBlank(message = "La imagen es obligatoria")
        @Size(max = 150, message = "El nombre de imagen es demasiado largo")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$",
                message = "Ingresa solo el nombre del archivo de imagen")
        String imagen,

        @NotNull(message = "Los parrafos son obligatorios")
        @Size(max = 30, message = "Se permiten hasta 30 parrafos")
        List<@NotBlank @Size(max = 4000) String> parrafos,

        @NotNull(message = "Las caracteristicas son obligatorias")
        @Size(max = 30, message = "Se permiten hasta 30 caracteristicas")
        List<@NotBlank @Size(max = 1000) String> caracteristicas) {
}
