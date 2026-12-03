package com.proyecto.servicios.model.onboarding;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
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
public class ClienteDTO {

    @NotBlank(message = "El primer nombre es obligatorio")
    @Size(min = 2, max = 62, message = "El primer nombre debe tener entre 2 y 62 caracteres")
    @Pattern(
            regexp = "^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ ]{2,62}$",
            message = "El primer nombre solo debe contener letras, acentos, Ñ y espacios"
    )
    private String nombre;

    @Pattern(
            regexp = "^$|^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ ]{2,62}$",
            message = "El segundo nombre debe tener entre 2 y 62 letras"
    )
    private String segundoNombre;

    @NotBlank(message = "El apellido paterno es obligatorio")
    @Size(min = 2, max = 62, message = "El apellido paterno debe tener entre 2 y 62 caracteres")
    @Pattern(
            regexp = "^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ ]{2,62}$",
            message = "El apellido paterno solo debe contener letras, acentos, Ñ y espacios"
    )
    private String apellidoPaterno;

    @Pattern(
            regexp = "^$|^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ ]{2,62}$",
            message = "El apellido materno debe tener entre 2 y 62 letras"
    )
    private String apellidoMaterno;

    @NotNull(message = "La fecha de nacimiento es obligatoria")
    @Past(message = "La fecha de nacimiento debe ser una fecha pasada")
    private LocalDate fechaNacimiento;

    @NotBlank(message = "La CURP es obligatoria")
    @Pattern(
            regexp = "^[A-Z]{4}[0-9]{6}[HM][A-Z]{2}[B-DF-HJ-NP-TV-Z]{3}[A-Z0-9][0-9]$",
            message = "Formato de CURP RENAPO inválido (exactamente 18 caracteres en mayúsculas)"
    )
    private String curp;

    @NotBlank(message = "El RFC es obligatorio")
    @Pattern(
            regexp = "^[A-ZÑ&]{3,4}[0-9]{6}[A-Z0-9]{3}$",
            message = "Formato de RFC SAT inválido (12 o 13 caracteres en mayúsculas)"
    )
    private String rfc;

    @NotBlank(message = "El género es obligatorio")
    private String sexo;

    @NotBlank(message = "La nacionalidad es obligatoria")
    @Size(min = 2, max = 50, message = "La nacionalidad debe tener entre 2 y 50 caracteres")
    private String nacionalidad;

    @NotBlank(message = "El estado civil es obligatorio")
    @Size(min = 3, max = 30, message = "El estado civil debe tener entre 3 y 30 caracteres")
    private String estadoCivil;

    @Pattern(regexp = "^$|^(0[1-9]|[12][0-9]|3[0-2]|NE)$", message = "Clave de entidad de nacimiento inválida (01-32 o NE)")
    private String entidadNacimiento;

    @Pattern(regexp = "^$|^[0-9]{2}$", message = "La clave INEGI de entidad debe tener exactamente 2 dígitos")
    private String claveEntidad;

    @Positive(message = "El ID de género debe ser un entero positivo")
    private Integer idGenero;

    @Positive(message = "El ID de nacionalidad debe ser un entero positivo")
    private Integer idNacionalidad;

    @Positive(message = "El ID de estado civil debe ser un entero positivo")
    private Integer idEstadoCivil;

    @Positive(message = "El ID de profesión debe ser un entero positivo")
    private Integer idProfesion;

    @Positive(message = "El ID de monto de operación debe ser un entero positivo")
    private Integer idMontoOperacion;

    @NotBlank(message = "El correo electrónico es obligatorio")
    @Size(max = 100, message = "El correo electrónico no debe superar los 100 caracteres")
    @Pattern(
            regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
            message = "Formato de correo electrónico inválido"
    )
    private String correoElectronico;

    @NotBlank(message = "El teléfono móvil es obligatorio")
    @Pattern(regexp = "^[0-9]{10}$", message = "El teléfono móvil debe tener exactamente 10 dígitos numéricos")
    private String telefonoMovil;

    @Pattern(regexp = "^$|^[0-9]{10}$", message = "El teléfono alternativo debe tener exactamente 10 dígitos numéricos")
    private String telefonoAlternativo;

    @NotBlank(message = "La ocupación / profesión es obligatoria")
    @Size(min = 2, max = 100, message = "La ocupación debe tener entre 2 y 100 caracteres")
    private String ocupacion;

    @NotBlank(message = "La empresa es obligatoria")
    @Size(min = 3, max = 100, message = "La empresa debe tener entre 3 y 100 caracteres")
    private String empresa;

    @NotNull(message = "El ingreso mensual es obligatorio")
    @DecimalMin(value = "0.01", message = "El ingreso mensual debe ser mayor o igual a $0.01")
    @DecimalMax(value = "9999999999.99", message = "El ingreso mensual excede el límite permitido")
    @Digits(integer = 10, fraction = 2, message = "El ingreso mensual debe tener máximo 10 enteros y 2 decimales")
    private BigDecimal ingresoMensual;

    @NotNull(message = "El domicilio es obligatorio")
    @Valid
    private DomicilioDTO domicilio;
}
