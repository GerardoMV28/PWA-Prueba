package com.proyecto.servicios.service;

import com.proyecto.servicios.model.producto.ProductoListResponse;

public interface ProductoService {

    /**
     * Consulta el catálogo externo de productos de GestoPago mediante Bearer Token.
     *
     * @return Respuesta estructurada con la lista de productos disponibles.
     */
    ProductoListResponse obtenerListaProductos();
}
