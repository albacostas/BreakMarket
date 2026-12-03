package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.*;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.model.BetTicket;
import com.albadiego.breakmarket.model.Couple;
import com.albadiego.breakmarket.model.Person;
import com.albadiego.breakmarket.repository.CoupleRepository;
import com.albadiego.breakmarket.repository.PersonRepository;
import com.albadiego.breakmarket.utils.enums.CoupleState;
import com.albadiego.breakmarket.utils.patch.JsonPatch;
import com.albadiego.breakmarket.utils.patch.JsonPatchOperation;
import com.albadiego.breakmarket.utils.patch.JsonPatchValidation;
import com.albadiego.breakmarket.utils.specifications.CoupleSpecification;
import com.albadiego.breakmarket.utils.specifications.TicketSpecification;
import lombok.AllArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

@Service
@AllArgsConstructor
@Transactional(readOnly = true)
public class CoupleService {
    private final CoupleRepository coupleRepository;
    private final PersonRepository personRepository;
    private final ObjectMapper mapper;
    private final PatchUtils patchUtils;

    public List<CoupleDto> findCouples(
            String firstMember,
            String secondMember
    ) {
        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<Couple> firstMemberFilter = CoupleSpecification.coupleMemberEquals(firstMember);
        Specification<Couple> secondMemberFilter = CoupleSpecification.coupleMemberEquals(secondMember);

        // TODO - Añadir el filtro de la fecha

        Specification<Couple> specification = Specification.where(firstMemberFilter).and(secondMemberFilter);

        List<Couple> results =  coupleRepository.findAll(specification);

        // Devolver los resultados como DTO
        return results
                .stream()
                .map(this::toDto)
                .toList();
    }

    public CoupleDto findCoupleByUuid(UUID uuid) throws CoupleNotFoundException {
        return coupleRepository
                .findById(uuid)
                .map(this::toDto)
                .orElseThrow( () -> new CoupleNotFoundException(uuid) );
    }

    @Transactional
    public CoupleDto insertCouple(CreateCoupleDto couple) throws PersonNotFoundException, CoupleAlreadyExistsException, InvalidCoupleSizeException {
        // Comprobar que la pareja está formada por dos integrantes
        if(couple.members().size() != 2) {
            throw new InvalidCoupleSizeException(couple.members());
        }

        // La pareja debe estar formada por dos personas distintas
        if(couple.members().get(0).equals(couple.members().get(1))) {
            throw new IllegalArgumentException("Los dos miembros de la pareja deben ser distintos");
        }

        // Buscar las Personas integrantes de la pareja
        Person personA = personRepository.findById(couple.members().get(0))
                .orElseThrow( () -> new PersonNotFoundException(couple.members().get(0)));
        Person personB = personRepository.findById(couple.members().get(1))
                .orElseThrow( () -> new PersonNotFoundException(couple.members().get(1)));

        // Crear el objeto Couple a partir de los parámetros
        Couple newCouple = new Couple();
        newCouple.setStatus(Enum.valueOf(CoupleState.class, couple.status()));      // No hace falta realizar la comprobación porque solo se reciben valores válidos
        newCouple.setStartDate(couple.startDate());
        newCouple.setPersonA(personA);
        newCouple.setPersonB(personB);

        // Comprobar si existe esta pareja
        boolean exists_A = coupleRepository.existsCoupleByPersonA_UuidAndPersonB_Uuid(personA.getUuid(), personB.getUuid());
        boolean exists_B = coupleRepository.existsCoupleByPersonA_UuidAndPersonB_Uuid(personB.getUuid(), personA.getUuid());

        // Insertar la pareja en la BD y coger el objeto creado
        if(exists_A || exists_B) {
            throw new CoupleAlreadyExistsException(personA, personB);
        }
        else {
            Couple createdCouple = coupleRepository.save(newCouple);

            // Devolver el nuevo usuario convertido a DTO
            return toDto(createdCouple);
        }
    }

    @Transactional
    public CoupleDto updateCouple(UUID uuid, List<Map<String, Object>> changes) throws CoupleNotFoundException, UnsupportedPatchPathException, InvalidEnumStateException {
        // Buscar la pareja en la base de datos
        Couple couple = coupleRepository.findById(uuid).orElseThrow( () -> new CoupleNotFoundException(uuid) );

        // Comprobar que no haya ninguna operación que no sea válida
        List<String> validPaths = List.of("/status");
        List<String> invalidPaths = JsonPatchValidation.validatePaths(validPaths, changes);
        List<List<String>> invalidStates = JsonPatchValidation.validateState(changes, CoupleState.class, "/status");

        // Si hay algún invalid path, lanzar una excepción
        if(!invalidPaths.isEmpty()){
            throw new UnsupportedPatchPathException(invalidPaths, validPaths);
        }

        // Si hay algún estado inválido, lanzar una excepción
        if(!invalidStates.isEmpty()){
            throw new InvalidEnumStateException(invalidStates, Stream.of(CoupleState.values()).map(CoupleState::name).toList());
        }

        // Convertir la pareja a su DTO, ya que solo los campos del DTO se pueden modificar
        CoupleDto coupleDto = toDto(couple);

        // Aplicar todos los cambios pasados por JSON Patch
        JsonNode node = mapper.convertValue(coupleDto, JsonNode.class);
        JsonNode patched = patchUtils.applyPatch(node, changes);

        // Convertir el JSON Node de vuelta a DTO
        CoupleDto updatedDto = mapper.convertValue(patched, CoupleDto.class);

        // Aplicar los cambios del DTO a la pareja de la BD. Solo puede cambiar el status
        couple.setStatus(updatedDto.status());

        // Actualizar el valor de la pareja en la BD
        return toDto(coupleRepository.save(couple));
    }

    private CoupleDto toDto(Couple couple) {
        List<Person> coupleMembers = List.of(couple.getPersonA(), couple.getPersonB());

        return new CoupleDto(
                couple.getUuid(),
                couple.getStatus(),
                couple.getStartDate(),
                couple.getEndDate(),
                coupleMembers.stream().map( member ->
                        new PersonDto(member.getUuid(), member.getFullName())
                ).toList()
        );
    }
}
