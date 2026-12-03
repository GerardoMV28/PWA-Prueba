package com.proyecto.servicios.model.producto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductoDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @JsonProperty("id")
    @JsonAlias({"idProducto", "productoId", "codigo"})
    private String id;

    @JsonProperty("idServicio")
    @JsonAlias({"servicioId", "serviceId", "servicio"})
    private String idServicio;

    @JsonProperty("sku")
    private String sku;

    @JsonProperty("nombre")
    @JsonAlias({"producto", "name", "titulo"})
    private String nombre;

    @JsonProperty("descripcion")
    @JsonAlias({"description", "detalle"})
    private String descripcion;

    @JsonProperty("precio")
    @JsonAlias({"monto", "price", "importe"})
    private BigDecimal precio;

    @JsonProperty("categoria")
    @JsonAlias({"category", "tipoServicio", "tipo"})
    private String categoria;

    @JsonProperty("logoUrl")
    @JsonAlias({"logo", "imagen", "imageUrl", "icono"})
    private String logoUrl;

    @JsonProperty("tipoReferencia")
    private String tipoReferencia;

    @JsonProperty("formatoReferencia")
    private String formatoReferencia;

    @JsonProperty("longitudMinReferencia")
    private Integer longitudMinReferencia;

    @JsonProperty("longitudMaxReferencia")
    private Integer longitudMaxReferencia;

    @JsonProperty("activo")
    private Boolean activo;
}
