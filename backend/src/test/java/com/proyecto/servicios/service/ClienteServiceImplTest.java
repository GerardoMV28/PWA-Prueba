package com.proyecto.servicios.service;

import com.proyecto.servicios.entity.onboarding.Cliente;
import com.proyecto.servicios.entity.onboarding.Cuenta;
import com.proyecto.servicios.entity.onboarding.Domicilio;
import com.proyecto.servicios.exception.BusinessException;
import com.proyecto.servicios.exception.ClienteNoEncontradoException;
import com.proyecto.servicios.exception.ConflictException;
import com.proyecto.servicios.model.onboarding.ClienteDTO;
import com.proyecto.servicios.model.onboarding.DomicilioDTO;
import com.proyecto.servicios.repositorys.onboarding.ClienteRepository;
import com.proyecto.servicios.repositorys.onboarding.CuentaRepository;
import com.proyecto.servicios.service.Impl.ClienteServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClienteServiceImplTest {

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private CuentaRepository cuentaRepository;

    private ClienteServiceImpl clienteService;
    private ClienteDTO dtoValido;

    @BeforeEach
    void setUp() {
        clienteService = new ClienteServiceImpl(clienteRepository, cuentaRepository);

        DomicilioDTO dom = DomicilioDTO.builder()
                .calle("Av. Reforma")
                .numeroExterior("120")
                .colonia("Centro")
                .municipio("Cuauhtémoc")
                .estado("Ciudad de México")
                .codigoPostal("06000")
                .pais("México")
                .build();

        dtoValido = ClienteDTO.builder()
                .nombre("Gerardo")
                .apellidoPaterno("Manzano")
                .apellidoMaterno("Gómez")
                .fechaNacimiento(LocalDate.of(2000, 5, 15))
                .curp("MAGO000515HDFRNR01")
                .rfc("MAGO000515AB1")
                .sexo("MASCULINO")
                .nacionalidad("Mexicana")
                .estadoCivil("Soltero")
                .correoElectronico("gerardo.manzano@ejemplo.com")
                .telefonoMovil("5512345678")
                .ocupacion("Ingeniero de Software")
                .empresa("Tech MX")
                .ingresoMensual(new BigDecimal("25000.00"))
                .domicilio(dom)
                .build();
    }

    @Test
    @DisplayName("Registro exitoso: guarda cliente y crea cuenta ACTIVA con saldo inicial de $1,000.00")
    void registrarCliente_Exitoso_CreaCuentaAutomatica() {
        when(clienteRepository.existsByCurp(anyString())).thenReturn(false);
        when(clienteRepository.existsByRfc(anyString())).thenReturn(false);
        when(clienteRepository.existsByCorreoElectronico(anyString())).thenReturn(false);
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> {
            Cliente c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });
        when(cuentaRepository.existsByNumeroCuenta(anyString())).thenReturn(false);

        Cliente resultado = clienteService.registrarCliente(dtoValido);

        assertNotNull(resultado);
        assertEquals(1L, resultado.getId());
        assertEquals("Gerardo", resultado.getNombre());

        ArgumentCaptor<Cuenta> cuentaCaptor = ArgumentCaptor.forClass(Cuenta.class);
        verify(cuentaRepository).save(cuentaCaptor.capture());

        Cuenta cuentaCreada = cuentaCaptor.getValue();
        assertTrue(cuentaCreada.getNumeroCuenta().startsWith("CTA-"));
        assertEquals(14, cuentaCreada.getNumeroCuenta().length());
        assertEquals(new BigDecimal("1000.00"), cuentaCreada.getSaldo());
        assertEquals("ACTIVA", cuentaCreada.getEstatus());
    }

    @Test
    @DisplayName("Regla de mayoría de edad: rechaza clientes menores de 18 años")
    void registrarCliente_MenorDeEdad_LanzaBusinessException() {
        dtoValido.setFechaNacimiento(LocalDate.now().minusYears(16));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> clienteService.registrarCliente(dtoValido));
        assertTrue(ex.getMessage().contains("mayor de edad"));
        verifyNoInteractions(cuentaRepository);
    }

    @Test
    @DisplayName("Regla de unicidad: rechaza CURP duplicada con ConflictException (409)")
    void registrarCliente_CurpDuplicada_LanzaConflictException() {
        when(clienteRepository.existsByCurp(dtoValido.getCurp())).thenReturn(true);

        ConflictException ex = assertThrows(ConflictException.class,
                () -> clienteService.registrarCliente(dtoValido));
        assertTrue(ex.getMessage().contains("CURP ya se encuentra registrada"));
        verifyNoInteractions(cuentaRepository);
    }

    @Test
    @DisplayName("Inmutabilidad: actualizar cliente modifica datos permitidos pero preserva CURP y RFC originales")
    void actualizarCliente_PreservaCurpYRfc() {
        Cliente existente = Cliente.builder()
                .id(1L)
                .nombre("Gerardo")
                .curp("CURP_ORIGINAL_18CH")
                .rfc("RFC_ORIG_13CH")
                .correoElectronico("gerardo.manzano@ejemplo.com")
                .activo(true)
                .domicilio(Domicilio.builder().id(10L).calle("Anterior").build())
                .build();

        when(clienteRepository.findById(1L)).thenReturn(Optional.of(existente));
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));

        dtoValido.setNombre("Gerardo Actualizado");
        dtoValido.setCurp("OTRACURP000000H000");
        dtoValido.setRfc("OTRORFC000001");

        Cliente actualizado = clienteService.actualizarCliente(1L, dtoValido);

        assertEquals("Gerardo Actualizado", actualizado.getNombre());
        assertEquals("CURP_ORIGINAL_18CH", actualizado.getCurp());
        assertEquals("RFC_ORIG_13CH", actualizado.getRfc());
    }

    @Test
    @DisplayName("Baja lógica: marca cliente inactivo y cuenta como INACTIVA")
    void bajaLogica_DesactivaClienteYCuenta() {
        Cliente existente = Cliente.builder().id(1L).activo(true).build();
        Cuenta cuenta = Cuenta.builder().id(5L).estatus("ACTIVA").cliente(existente).build();

        when(clienteRepository.findById(1L)).thenReturn(Optional.of(existente));
        when(cuentaRepository.findByClienteId(1L)).thenReturn(Optional.of(cuenta));

        clienteService.bajaLogica(1L);

        assertFalse(existente.getActivo());
        assertEquals("INACTIVA", cuenta.getEstatus());
        verify(clienteRepository).save(existente);
        verify(cuentaRepository).save(cuenta);
    }

    @Test
    @DisplayName("Búsqueda por CURP inexistente lanza ClienteNoEncontradoException")
    void buscarPorCurp_NoExiste_LanzaExcepcion() {
        when(clienteRepository.findByCurp("NOEXISTE")).thenReturn(Optional.empty());

        assertThrows(ClienteNoEncontradoException.class,
                () -> clienteService.buscarPorCurp("NOEXISTE"));
    }
}
