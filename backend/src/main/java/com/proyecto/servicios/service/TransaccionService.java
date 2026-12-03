package com.proyecto.servicios.service;

import com.proyecto.servicios.model.transaccion.ConciliarTransaccionRequest;
import com.proyecto.servicios.model.transaccion.PagarServicioRequest;
import com.proyecto.servicios.model.transaccion.TransaccionResponse;
import com.proyecto.servicios.model.transaccion.ValidarReferenciaRequest;
import com.proyecto.servicios.model.transaccion.ValidarReferenciaResponse;

import java.util.List;

public interface TransaccionService {

    ValidarReferenciaResponse validarReferencia(ValidarReferenciaRequest request);

    TransaccionResponse procesarPagoServicio(PagarServicioRequest request);

    TransaccionResponse consultarPorFolio(String folio);

    TransaccionResponse consultarPorFolioYCliente(String folio, Long clienteId);

    List<TransaccionResponse> consultarPorCuenta(String numeroCuenta);

    List<TransaccionResponse> consultarPorCliente(Long clienteId);

    List<TransaccionResponse> consultarPorClienteConFechas(Long clienteId, String desde, String hasta);

    TransaccionResponse conciliarTransaccion(String folio, ConciliarTransaccionRequest request);
}
