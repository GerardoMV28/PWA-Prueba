package com.proyecto.servicios.entity.onboarding;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Entity
@Table(name = "clientes")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cliente {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 70)
    private String nombre;

    @Column(name = "segundo_nombre", length = 70)
    private String segundoNombre;

    @Column(name = "apellido_paterno", nullable = false, length = 70)
    private String apellidoPaterno;

    @Column(name = "apellido_materno", length = 70)
    private String apellidoMaterno;

    @Column(name = "fecha_nacimiento", nullable = false)
    private LocalDate fechaNacimiento;

    @Column(nullable = false, unique = true, length = 18)
    private String curp;

    @Column(nullable = false, unique = true, length = 13)
    private String rfc;

    @Column(nullable = false, length = 20)
    private String sexo;

    @Column(nullable = false, length = 50)
    private String nacionalidad;

    @Column(name = "estado_civil", nullable = false, length = 30)
    private String estadoCivil;

    @Column(name = "entidad_nacimiento", length = 4)
    private String entidadNacimiento;

    @Column(name = "clave_entidad", length = 2)
    private String claveEntidad;

    @Column(name = "id_genero")
    private Integer idGenero;

    @Column(name = "id_nacionalidad")
    private Integer idNacionalidad;

    @Column(name = "id_estado_civil")
    private Integer idEstadoCivil;

    @Column(name = "id_profesion")
    private Integer idProfesion;

    @Column(name = "id_monto_operacion")
    private Integer idMontoOperacion;

    @Column(name = "monto_operacion_max", precision = 15, scale = 2)
    private BigDecimal montoOperacionMax;

    @Column(name = "correo_electronico", nullable = false, unique = true, length = 100)
    private String correoElectronico;

    @Column(name = "telefono_movil", nullable = false, unique = true, length = 10)
    private String telefonoMovil;

    @Column(name = "telefono_alternativo", length = 10)
    private String telefonoAlternativo;

    @Column(nullable = false, length = 100)
    private String ocupacion;

    @Column(nullable = false, length = 100)
    private String empresa;

    @Column(name = "ingreso_mensual", nullable = false, precision = 15, scale = 2)
    private BigDecimal ingresoMensual;

    @Column(nullable = false)
    private Boolean activo;

    @Column(name = "fecha_registro", nullable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;

    @OneToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "domicilio_id", referencedColumnName = "id", nullable = false)
    private Domicilio domicilio;

    @PrePersist
    protected void alCrear() {
        LocalDateTime ahora = LocalDateTime.now(ZONA_MEXICO);
        if (this.activo == null) {
            this.activo = Boolean.TRUE;
        }
        this.fechaRegistro = ahora;
        this.fechaActualizacion = ahora;
    }

    @PreUpdate
    protected void alActualizar() {
        this.fechaActualizacion = LocalDateTime.now(ZONA_MEXICO);
    }
}
