package com.proyecto.servicios.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1/catalogos")
@Slf4j
@Tag(name = "Catálogos", description = "Catálogos oficiales INEGI para onboarding, perfil y límites de operación")
public class CatalogoController {

    public static final Map<Integer, BigDecimal> MONTOS_OPERACION_MAX = Map.ofEntries(
            Map.entry(1, new BigDecimal("5000.00")),
            Map.entry(2, new BigDecimal("10000.00")),
            Map.entry(3, new BigDecimal("15000.00")),
            Map.entry(4, new BigDecimal("20000.00")),
            Map.entry(5, new BigDecimal("25000.00")),
            Map.entry(6, new BigDecimal("30000.00")),
            Map.entry(7, new BigDecimal("35000.00")),
            Map.entry(8, new BigDecimal("40000.00")),
            Map.entry(9, new BigDecimal("45000.00")),
            Map.entry(10, new BigDecimal("50000.00"))
    );

    private Map<String, List<Map<String, Object>>> municipiosPorEntidad = Collections.emptyMap();

    @PostConstruct
    void cargarMunicipiosInegi() {
        try (InputStream is = new ClassPathResource("catalogos/municipios_inegi.json").getInputStream()) {
            ObjectMapper mapper = new ObjectMapper();
            this.municipiosPorEntidad = mapper.readValue(
                    is,
                    new TypeReference<Map<String, List<Map<String, Object>>>>() {}
            );
            int total = this.municipiosPorEntidad.values().stream().mapToInt(List::size).sum();
            log.info("Catálogo oficial INEGI cargado: {} entidades, {} municipios totales",
                    this.municipiosPorEntidad.size(), total);
        } catch (Exception ex) {
            log.error("No fue posible cargar catalogos/municipios_inegi.json: {}", ex.getMessage());
            this.municipiosPorEntidad = Collections.emptyMap();
        }
    }

    @GetMapping("/generos")
    @Operation(summary = "Catálogo de géneros")
    public ResponseEntity<List<Map<String, Object>>> generos() {
        return ResponseEntity.ok(List.of(
                Map.of("id", 1, "clave", "H", "nombre", "MASCULINO"),
                Map.of("id", 2, "clave", "M", "nombre", "FEMENINO")
        ));
    }

    @GetMapping("/nacionalidades")
    @Operation(summary = "Catálogo de nacionalidades")
    public ResponseEntity<List<Map<String, Object>>> nacionalidades() {
        return ResponseEntity.ok(List.of(
                Map.of("id", 1, "nombre", "Mexicana"),
                Map.of("id", 2, "nombre", "Estadounidense"),
                Map.of("id", 3, "nombre", "Canadiense"),
                Map.of("id", 4, "nombre", "Española"),
                Map.of("id", 5, "nombre", "Colombiana"),
                Map.of("id", 6, "nombre", "Argentina"),
                Map.of("id", 7, "nombre", "Otra")
        ));
    }

    @GetMapping("/estados-civiles")
    @Operation(summary = "Catálogo de estados civiles")
    public ResponseEntity<List<Map<String, Object>>> estadosCiviles() {
        return ResponseEntity.ok(List.of(
                Map.of("id", 1, "nombre", "Soltero(a)"),
                Map.of("id", 2, "nombre", "Casado(a)"),
                Map.of("id", 3, "nombre", "Unión Libre"),
                Map.of("id", 4, "nombre", "Divorciado(a)"),
                Map.of("id", 5, "nombre", "Viudo(a)")
        ));
    }

    @GetMapping("/profesiones")
    @Operation(summary = "Catálogo de profesiones / ocupaciones")
    public ResponseEntity<List<Map<String, Object>>> profesiones() {
        return ResponseEntity.ok(List.of(
                Map.of("id", 1, "nombre", "Ingeniería en Sistemas / TI"),
                Map.of("id", 2, "nombre", "Administración y Finanzas"),
                Map.of("id", 3, "nombre", "Contaduría Pública"),
                Map.of("id", 4, "nombre", "Derecho"),
                Map.of("id", 5, "nombre", "Medicina / Salud"),
                Map.of("id", 6, "nombre", "Docencia / Educación"),
                Map.of("id", 7, "nombre", "Comercio / Ventas"),
                Map.of("id", 8, "nombre", "Estudiante"),
                Map.of("id", 9, "nombre", "Emprendedor / Independiente"),
                Map.of("id", 10, "nombre", "Otra profesión")
        ));
    }

    @GetMapping("/montos-operacion")
    @Operation(summary = "Catálogo de rangos de monto de operación (incrementos de $5,000 MXN)")
    public ResponseEntity<List<Map<String, Object>>> montosOperacion() {
        return ResponseEntity.ok(List.of(
                rango(1, "Hasta $5,000 MXN", 0.01, 5000.00),
                rango(2, "$5,000.01 a $10,000 MXN", 5000.01, 10000.00),
                rango(3, "$10,000.01 a $15,000 MXN", 10000.01, 15000.00),
                rango(4, "$15,000.01 a $20,000 MXN", 15000.01, 20000.00),
                rango(5, "$20,000.01 a $25,000 MXN", 20000.01, 25000.00),
                rango(6, "$25,000.01 a $30,000 MXN", 25000.01, 30000.00),
                rango(7, "$30,000.01 a $35,000 MXN", 30000.01, 35000.00),
                rango(8, "$35,000.01 a $40,000 MXN", 35000.01, 40000.00),
                rango(9, "$40,000.01 a $45,000 MXN", 40000.01, 45000.00),
                rango(10, "$45,000.01 a $50,000 MXN", 45000.01, 50000.00)
        ));
    }

    @GetMapping("/entidades")
    @Operation(summary = "Catálogo de entidades federativas (01-32 INEGI + NE Extranjero con clave CURP)")
    public ResponseEntity<List<Map<String, Object>>> entidades() {
        return ResponseEntity.ok(List.of(
                ent("01", "AS", "Aguascalientes"),
                ent("02", "BC", "Baja California"),
                ent("03", "BS", "Baja California Sur"),
                ent("04", "CC", "Campeche"),
                ent("05", "CL", "Coahuila"),
                ent("06", "CM", "Colima"),
                ent("07", "CS", "Chiapas"),
                ent("08", "CH", "Chihuahua"),
                ent("09", "DF", "Ciudad de México"),
                ent("10", "DG", "Durango"),
                ent("11", "GT", "Guanajuato"),
                ent("12", "GR", "Guerrero"),
                ent("13", "HG", "Hidalgo"),
                ent("14", "JC", "Jalisco"),
                ent("15", "MC", "Estado de México"),
                ent("16", "MN", "Michoacán"),
                ent("17", "MS", "Morelos"),
                ent("18", "NT", "Nayarit"),
                ent("19", "NL", "Nuevo León"),
                ent("20", "OC", "Oaxaca"),
                ent("21", "PL", "Puebla"),
                ent("22", "QT", "Querétaro"),
                ent("23", "QR", "Quintana Roo"),
                ent("24", "SP", "San Luis Potosí"),
                ent("25", "SL", "Sinaloa"),
                ent("26", "SR", "Sonora"),
                ent("27", "TC", "Tabasco"),
                ent("28", "TS", "Tamaulipas"),
                ent("29", "TL", "Tlaxcala"),
                ent("30", "VZ", "Veracruz"),
                ent("31", "YN", "Yucatán"),
                ent("32", "ZS", "Zacatecas"),
                ent("NE", "NE", "Nacido en el Extranjero")
        ));
    }

    @GetMapping("/municipios/{claveEntidad}")
    @Operation(summary = "Catálogo completo oficial INEGI de municipios por clave de entidad (2,478 municipios)")
    public ResponseEntity<List<Map<String, Object>>> municipios(@PathVariable String claveEntidad) {
        String clave = claveEntidad.trim().toUpperCase();
        List<Map<String, Object>> lista = municipiosPorEntidad.getOrDefault(clave, Collections.emptyList());
        return ResponseEntity.ok(lista);
    }

    private Map<String, Object> rango(int id, String desc, double min, double max) {
        return Map.of("id", id, "descripcion", desc, "minAmount", min, "maxAmount", max);
    }

    private Map<String, Object> ent(String clave, String curpCode, String nombre) {
        return Map.of("clave", clave, "codigoCurp", curpCode, "nombre", nombre);
    }
}
