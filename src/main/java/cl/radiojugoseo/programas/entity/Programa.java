package cl.radiojugoseo.programas.entity;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "programas")
public class Programa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "descripcion", length = 500)
    private String descripcion;

    @Column(name = "locutor_id")
    private Long locutorId;

    // Campos legados: siguen disponibles para clientes que aún no envían 'horarios'.
    @Enumerated(EnumType.STRING)
    @Column(name = "dia_semana", nullable = false, length = 15)
    private DayOfWeek diaSemana;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "hora_fin", nullable = false)
    private LocalTime horaFin;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private Instant fechaCreacion = Instant.now();

    // Contenido que ya mostraba el frontend original.
    @Column(name = "slug", length = 120)
    private String slug;

    @Column(name = "conductor", length = 100)
    private String conductor;

    @Column(name = "imagen", length = 150)
    private String imagen;

    @Column(name = "horario_detalle", length = 150)
    private String horarioDetalle;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "parrafos", columnDefinition = "json")
    private List<String> parrafos = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "caracteristicas", columnDefinition = "json")
    private List<String> caracteristicas = new ArrayList<>();

    @OneToMany(mappedBy = "programa", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProgramaHorario> horarios = new ArrayList<>();

    public Programa() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public Long getLocutorId() { return locutorId; }
    public void setLocutorId(Long locutorId) { this.locutorId = locutorId; }

    public DayOfWeek getDiaSemana() { return diaSemana; }
    public void setDiaSemana(DayOfWeek diaSemana) { this.diaSemana = diaSemana; }

    public LocalTime getHoraInicio() { return horaInicio; }
    public void setHoraInicio(LocalTime horaInicio) { this.horaInicio = horaInicio; }

    public LocalTime getHoraFin() { return horaFin; }
    public void setHoraFin(LocalTime horaFin) { this.horaFin = horaFin; }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

    public Instant getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(Instant fechaCreacion) { this.fechaCreacion = fechaCreacion; }

    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }

    public String getConductor() { return conductor; }
    public void setConductor(String conductor) { this.conductor = conductor; }

    public String getImagen() { return imagen; }
    public void setImagen(String imagen) { this.imagen = imagen; }

    public String getHorarioDetalle() { return horarioDetalle; }
    public void setHorarioDetalle(String horarioDetalle) { this.horarioDetalle = horarioDetalle; }

    public List<String> getParrafos() { return parrafos; }
    public void setParrafos(List<String> parrafos) {
        this.parrafos = parrafos == null ? new ArrayList<>() : new ArrayList<>(parrafos);
    }

    public List<String> getCaracteristicas() { return caracteristicas; }
    public void setCaracteristicas(List<String> caracteristicas) {
        this.caracteristicas = caracteristicas == null ? new ArrayList<>() : new ArrayList<>(caracteristicas);
    }

    public List<ProgramaHorario> getHorarios() { return horarios; }

    public void agregarHorario(ProgramaHorario horario) {
        horario.setPrograma(this);
        horarios.add(horario);
    }
}
