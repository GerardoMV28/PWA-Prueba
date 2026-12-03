package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.controller.CatalogoController;
import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.onboarding.Domicilio;
import com.proyecto.servicios.exception.AccessDeniedException;
import com.proyecto.servicios.exception.BusinessException;
import com.proyecto.servicios.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.exception.ConflictException;
import com.proyecto.servicios.model.onboarding.ClienteDTO;
import com.proyecto.servicios.model.onboarding.DomicilioDTO;
import com.proyecto.servicios.repositorys.onboarding.ClienteRepository;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.service.ClienteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class ClienteServiceImpl implements ClienteService {

    private static final ZoneId ZONA_MEXICO = ZoneId.of("America/Mexico_City");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final BigDecimal SALDO_INICIAL = new BigDecimal("1000.00");
    private static final int EDAD_MINIMA = 18;

    private final ClienteRepository clienteRepository;
    private final CuentaRepository cuentaRepository;

    @Override
    @Transactional
    public Cliente registrarCliente(ClienteDTO dto) {
        validarMayoriaDeEdad(dto.getFechaNacimiento());
        validarTelefonos(dto.getTelefonoMovil(), dto.getTelefonoAlternativo());
        validarUnicidadRegistro(dto);

        BigDecimal montoOperacionMax = resolverMontoOperacionMax(dto.getIdMontoOperacion());

        Domicilio domicilio = construirDomicilio(dto.getDomicilio());
        Cliente cliente = Cliente.builder()
                .nombre(dto.getNombre().trim())
                .segundoNombre(trimONull(dto.getSegundoNombre()))
                .apellidoPaterno(dto.getApellidoPaterno().trim())
                .apellidoMaterno(trimONull(dto.getApellidoMaterno()))
                .fechaNacimiento(dto.getFechaNacimiento())
                .curp(dto.getCurp().trim().toUpperCase())
                .rfc(dto.getRfc().trim().toUpperCase())
                .sexo(dto.getSexo().trim())
                .nacionalidad(dto.getNacionalidad().trim())
                .estadoCivil(dto.getEstadoCivil().trim())
                .entidadNacimiento(trimONull(dto.getEntidadNacimiento()))
                .claveEntidad(trimONull(dto.getClaveEntidad()))
                .idGenero(dto.getIdGenero())
                .idNacionalidad(dto.getIdNacionalidad())
                .idEstadoCivil(dto.getIdEstadoCivil())
                .idProfesion(dto.getIdProfesion())
                .idMontoOperacion(dto.getIdMontoOperacion())
                .montoOperacionMax(montoOperacionMax)
                .correoElectronico(dto.getCorreoElectronico().trim().toLowerCase())
                .telefonoMovil(dto.getTelefonoMovil().trim())
                .telefonoAlternativo(trimONull(dto.getTelefonoAlternativo()))
                .ocupacion(dto.getOcupacion().trim())
                .empresa(dto.getEmpresa().trim())
                .ingresoMensual(dto.getIngresoMensual())
                .activo(Boolean.TRUE)
                .domicilio(domicilio)
                .build();

        Cliente clienteGuardado = clienteRepository.save(cliente);

        Cuenta cuenta = Cuenta.builder()
                .numeroCuenta(generarNumeroCuentaUnico())
                .saldo(SALDO_INICIAL)
                .tipoCuenta("AHORRO")
                .estatus("ACTIVA")
                .cliente(clienteGuardado)
                .build();

        cuentaRepository.save(cuenta);
        log.info("Cliente registrado con ID {} y cuenta automática {}", clienteGuardado.getId(), cuenta.getNumeroCuenta());

        return clienteGuardado;
    }

    @Override
    @Transactional
    public Cliente actualizarPerfilPropio(Long clienteId, ClienteDTO dto) {
        Cliente cliente = obtenerClientePorId(clienteId);
        // Anti-IDOR: verificar que CURP y RFC coincidan con los del titular del JWT
        if (dto.getCurp() != null && !dto.getCurp().trim().equalsIgnoreCase(cliente.getCurp())) {
            throw new AccessDeniedException("No tienes permiso para modificar registros con una CURP distinta a la tuya (ACCESS_DENIED).");
        }
        if (dto.getRfc() != null && !dto.getRfc().trim().equalsIgnoreCase(cliente.getRfc())) {
            throw new AccessDeniedException("No tienes permiso para modificar registros con un RFC distinto al tuyo (ACCESS_DENIED).");
        }
        return actualizarCliente(clienteId, dto);
    }

    @Override
    @Transactional
    public Cliente actualizarCliente(Long id, ClienteDTO dto) {
        Cliente cliente = obtenerClientePorId(id);

        if (Boolean.FALSE.equals(cliente.getActivo())) {
            throw new BusinessException("No se puede actualizar la información de un cliente inactivo.");
        }

        validarMayoriaDeEdad(dto.getFechaNacimiento());
        validarTelefonos(dto.getTelefonoMovil(), dto.getTelefonoAlternativo());

        String nuevoCorreo = dto.getCorreoElectronico().trim().toLowerCase();
        if (!cliente.getCorreoElectronico().equalsIgnoreCase(nuevoCorreo)
                && clienteRepository.existsByCorreoElectronico(nuevoCorreo)) {
            throw new ConflictException("CORREO_DUPLICADO", "El correo electrónico ya se encuentra registrado en el sistema.");
        }

        String nuevoTelefono = dto.getTelefonoMovil().trim();
        if (!nuevoTelefono.equals(cliente.getTelefonoMovil())
                && clienteRepository.existsByTelefonoMovil(nuevoTelefono)) {
            throw new ConflictException("TELEFONO_DUPLICADO", "El teléfono móvil ya se encuentra registrado en el sistema.");
        }

        // Datos modificables; CURP y RFC permanecen inmutables
        cliente.setNombre(dto.getNombre().trim());
        cliente.setSegundoNombre(trimONull(dto.getSegundoNombre()));
        cliente.setApellidoPaterno(dto.getApellidoPaterno().trim());
        cliente.setApellidoMaterno(trimONull(dto.getApellidoMaterno()));
        cliente.setFechaNacimiento(dto.getFechaNacimiento());
        cliente.setSexo(dto.getSexo().trim());
        cliente.setNacionalidad(dto.getNacionalidad().trim());
        cliente.setEstadoCivil(dto.getEstadoCivil().trim());
        if (dto.getEntidadNacimiento() != null) cliente.setEntidadNacimiento(trimONull(dto.getEntidadNacimiento()));
        if (dto.getClaveEntidad() != null) cliente.setClaveEntidad(trimONull(dto.getClaveEntidad()));
        if (dto.getIdGenero() != null) cliente.setIdGenero(dto.getIdGenero());
        if (dto.getIdNacionalidad() != null) cliente.setIdNacionalidad(dto.getIdNacionalidad());
        if (dto.getIdEstadoCivil() != null) cliente.setIdEstadoCivil(dto.getIdEstadoCivil());
        if (dto.getIdProfesion() != null) cliente.setIdProfesion(dto.getIdProfesion());
        if (dto.getIdMontoOperacion() != null) {
            cliente.setIdMontoOperacion(dto.getIdMontoOperacion());
            cliente.setMontoOperacionMax(resolverMontoOperacionMax(dto.getIdMontoOperacion()));
        }

        cliente.setCorreoElectronico(nuevoCorreo);
        cliente.setTelefonoMovil(nuevoTelefono);
        cliente.setTelefonoAlternativo(trimONull(dto.getTelefonoAlternativo()));
        cliente.setOcupacion(dto.getOcupacion().trim());
        cliente.setEmpresa(dto.getEmpresa().trim());
        cliente.setIngresoMensual(dto.getIngresoMensual());

        if (cliente.getDomicilio() != null && dto.getDomicilio() != null) {
            actualizarDomicilio(cliente.getDomicilio(), dto.getDomicilio());
        }

        return clienteRepository.save(cliente);
    }

    @Override
    @Transactional
    public void bajaLogica(Long id) {
        Cliente cliente = obtenerClientePorId(id);
        cliente.setActivo(Boolean.FALSE);

        cuentaRepository.findByClienteId(id).ifPresent(cuenta -> {
            cuenta.setEstatus("INACTIVA");
            cuentaRepository.save(cuenta);
        });

        clienteRepository.save(cliente);
        log.info("Baja lógica aplicada al cliente ID {} y su cuenta asociada", id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cliente> obtenerTodos() {
        return clienteRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public Cliente buscarPorId(Long id) {
        return obtenerClientePorId(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Cliente buscarPorCurp(String curp) {
        return clienteRepository.findByCurp(curp)
                .orElseThrow(() -> new ClienteNoEncontradoException("Cliente no encontrado con CURP: " + curp));
    }

    @Override
    @Transactional(readOnly = true)
    public Cliente buscarPorRfc(String rfc) {
        return clienteRepository.findByRfc(rfc)
                .orElseThrow(() -> new ClienteNoEncontradoException("Cliente no encontrado con RFC: " + rfc));
    }

    @Override
    @Transactional(readOnly = true)
    public Cliente buscarPorCorreo(String correo) {
        return clienteRepository.findByCorreoElectronico(correo)
                .orElseThrow(() -> new ClienteNoEncontradoException("Cliente no encontrado con correo: " + correo));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cliente> buscarActivos() {
        return clienteRepository.findByActivoTrue();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cliente> buscarPorRangoFechas(LocalDateTime inicio, LocalDateTime fin) {
        return clienteRepository.findByFechaRegistroBetween(inicio, fin);
    }

    private void validarMayoriaDeEdad(LocalDate fechaNacimiento) {
        if (fechaNacimiento == null) {
            throw new BusinessException("La fecha de nacimiento es obligatoria.");
        }
        int edad = Period.between(fechaNacimiento, LocalDate.now(ZONA_MEXICO)).getYears();
        if (edad < EDAD_MINIMA) {
            throw new BusinessException("El cliente debe ser mayor de edad (18 años o más).");
        }
        if (edad > 120) {
            throw new BusinessException("La fecha de nacimiento no es válida (edad máxima permitida: 120 años).");
        }
    }

    private void validarTelefonos(String movil, String alternativo) {
        if (movil != null && movil.trim().matches("^0+$")) {
            throw new BusinessException("El teléfono móvil no puede contener solo ceros.");
        }
        if (alternativo != null && !alternativo.isBlank() && alternativo.trim().matches("^0+$")) {
            throw new BusinessException("El teléfono alternativo no puede contener solo ceros.");
        }
    }

    private void validarUnicidadRegistro(ClienteDTO dto) {
        if (clienteRepository.existsByCurp(dto.getCurp().trim().toUpperCase())) {
            throw new ConflictException("CURP_DUPLICADA", "La CURP ya se encuentra registrada en el sistema.");
        }
        if (clienteRepository.existsByRfc(dto.getRfc().trim().toUpperCase())) {
            throw new ConflictException("RFC_DUPLICADO", "El RFC ya se encuentra registrado en el sistema.");
        }
        if (clienteRepository.existsByCorreoElectronico(dto.getCorreoElectronico().trim().toLowerCase())) {
            throw new ConflictException("CORREO_DUPLICADO", "El correo electrónico ya se encuentra registrado en el sistema.");
        }
        if (clienteRepository.existsByTelefonoMovil(dto.getTelefonoMovil().trim())) {
            throw new ConflictException("TELEFONO_DUPLICADO", "El teléfono móvil ya se encuentra registrado en el sistema.");
        }
    }

    private BigDecimal resolverMontoOperacionMax(Integer idMontoOperacion) {
        if (idMontoOperacion == null) {
            return null;
        }
        BigDecimal max = CatalogoController.MONTOS_OPERACION_MAX.get(idMontoOperacion);
        if (max == null) {
            throw new BusinessException("El rango de monto de operación seleccionado no es válido.");
        }
        return max;
    }

    private String trimONull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private Domicilio construirDomicilio(DomicilioDTO dto) {
        return Domicilio.builder()
                .calle(dto.getCalle().trim())
                .numeroExterior(dto.getNumeroExterior().trim())
                .numeroInterior(trimONull(dto.getNumeroInterior()))
                .colonia(dto.getColonia().trim())
                .municipio(dto.getMunicipio().trim())
                .estado(dto.getEstado().trim())
                .codigoPostal(dto.getCodigoPostal().trim())
                .pais(dto.getPais().trim())
                .build();
    }

    private void actualizarDomicilio(Domicilio entidad, DomicilioDTO dto) {
        entidad.setCalle(dto.getCalle().trim());
        entidad.setNumeroExterior(dto.getNumeroExterior().trim());
        entidad.setNumeroInterior(trimONull(dto.getNumeroInterior()));
        entidad.setColonia(dto.getColonia().trim());
        entidad.setMunicipio(dto.getMunicipio().trim());
        entidad.setEstado(dto.getEstado().trim());
        entidad.setCodigoPostal(dto.getCodigoPostal().trim());
        entidad.setPais(dto.getPais().trim());
    }

    private Cliente obtenerClientePorId(Long id) {
        return clienteRepository.findById(id)
                .orElseThrow(() -> new ClienteNoEncontradoException("Cliente no encontrado con ID: " + id));
    }

    private String generarNumeroCuentaUnico() {
        String numeroCuenta;
        do {
            long digitos = SECURE_RANDOM.nextLong(1_000_000_000L, 10_000_000_000L);
            numeroCuenta = "CTA-" + digitos;
        } while (cuentaRepository.existsByNumeroCuenta(numeroCuenta));
        return numeroCuenta;
    }
}
