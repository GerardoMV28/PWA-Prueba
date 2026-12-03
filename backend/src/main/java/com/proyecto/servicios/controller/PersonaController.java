package com.proyecto.servicios.controller;

import com.proyecto.servicios.model.EliminaPersonaRequest;
import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.PersonasRequest;
import com.proyecto.servicios.service.PersonaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "Personas", description = "Operaciones base de registro, actualización y eliminación de personas")
public class PersonaController {

    private final PersonaService personaService;

    @PostMapping(value = "/personas", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Crear persona", description = "Registra una nueva persona en el módulo base")
    public ResponseEntity<GenericResponse> crearPersona(@Valid @RequestBody PersonasRequest personasRequest) {
        return ResponseEntity.ok(personaService.creaPersona(personasRequest));
    }

    @PutMapping(value = "/personasActualiza", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Actualizar persona", description = "Actualiza los apellidos de una persona localizada por nombre")
    public ResponseEntity<GenericResponse> actualizarPersona(@Valid @RequestBody PersonasRequest personasRequest) {
        return ResponseEntity.ok(personaService.actualizaPersona(personasRequest));
    }

    @PutMapping(value = "/personasElimina", produces = MediaType.APPLICATION_JSON_VALUE, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Eliminar persona", description = "Elimina una persona localizada por nombre")
    public ResponseEntity<GenericResponse> eliminarPersona(@Valid @RequestBody EliminaPersonaRequest request) {
        return ResponseEntity.ok(personaService.eliminaPersona(request));
    }
}
