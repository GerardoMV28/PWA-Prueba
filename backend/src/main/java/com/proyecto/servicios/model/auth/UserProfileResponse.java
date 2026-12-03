package com.proyecto.servicios.model.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.proyecto.servicios.model.onboarding.DomicilioDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserProfileResponse {

    private Long usuarioId;
    private Long clienteId;
    private String username;
    private String correoElectronico;
    private String nombre;
    private String segundoNombre;
    private String apellidoPaterno;
    private String apellidoMaterno;
    private String nombreCompleto;
    private LocalDate fechaNacimiento;
    private String curp;
    private String rfc;
    private String sexo;
    private String nacionalidad;
    private String estadoCivil;
    private String entidadNacimiento;
    private String claveEntidad;
    private Integer idGenero;
    private Integer idNacionalidad;
    private Integer idEstadoCivil;
    private Integer idProfesion;
    private Integer idMontoOperacion;
    private BigDecimal montoOperacionMax;
    private String telefonoMovil;
    private String telefonoAlternativo;
    private String ocupacion;
    private String empresa;
    private BigDecimal ingresoMensual;
    private DomicilioDTO domicilio;
    private String numeroCuenta;
    private BigDecimal saldoDisponible;
    private String estatusCuenta;
    private Boolean totpEnabled;
}
