package com.proyecto.servicios.service.Impl;

import com.proyecto.servicios.entity.sf.Personas;
import com.proyecto.servicios.model.EliminaPersonaRequest;
import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.PersonaResponse;
import com.proyecto.servicios.model.PersonasRequest;
import com.proyecto.servicios.repositorys.sf.PersonasRepository;
import com.proyecto.servicios.service.PersonaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class PersonasServiceImpl implements PersonaService {

    private final PersonasRepository personasRepository;

    @Override
    @Transactional
    public PersonaResponse creaPersona(PersonasRequest personasRequest) {
        Personas persona = new Personas();
        persona.setNombre(personasRequest.getNombre());
        persona.setApellidoP(personasRequest.getApellidoP());
        persona.setApellidoMaterno(personasRequest.getApellidoMaterno());

        Personas guardada = personasRepository.save(persona);
        log.info("Persona registrada correctamente con id={}", guardada.getId());

        PersonaResponse response = new PersonaResponse();
        BeanUtils.copyProperties(guardada, response);
        response.setCodigo(1);
        response.setMensaje("Exito");
        return response;
    }

    @Override
    @Transactional
    public GenericResponse actualizaPersona(PersonasRequest personasRequest) {
        GenericResponse response = new GenericResponse();
        Optional<Personas> personaOpt = personasRepository.findByNombre(personasRequest.getNombre());

        if (personaOpt.isPresent()) {
            Personas persona = personaOpt.get();
            persona.setApellidoP(personasRequest.getApellidoP());
            persona.setApellidoMaterno(personasRequest.getApellidoMaterno());
            personasRepository.save(persona);
            response.setCodigo(0);
            response.setMensaje("La persona ha sido actualizada correctamente");
        } else {
            response.setCodigo(1);
            response.setMensaje("La persona no existe");
        }
        return response;
    }

    @Override
    @Transactional
    public GenericResponse eliminaPersona(EliminaPersonaRequest eliminaPersonaRequest) {
        GenericResponse response = new GenericResponse();
        Optional<Personas> personaOpt = personasRepository.findByNombre(eliminaPersonaRequest.getNombre());

        if (personaOpt.isPresent()) {
            personasRepository.delete(personaOpt.get());
            response.setCodigo(0);
            response.setMensaje("La persona ha sido eliminada correctamente");
        } else {
            response.setCodigo(1);
            response.setMensaje("La persona no existe");
        }
        return response;
    }
}
