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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

@Service
@AllArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("isAuthenticated()")
public class CoupleService {
    private final CoupleRepository coupleRepository;
    private final PersonRepository personRepository;
    private final ObjectMapper mapper;
    private final PatchUtils patchUtils;

    // Solo usuarios autenticados
    public Page<CoupleDto> findCouples(
            List<UUID> members,
            List<String> names,
            String status,
            Pageable page
    ) {
        // Crear una Specification que combine los parámetros que no sean nulos de todos los posibles
        Specification<Couple> memberFilter = CoupleSpecification.coupleMemberEquals(members);
        Specification<Couple> nameFilter = CoupleSpecification.coupleNameEquals(names);
        Specification<Couple> statusFilter = CoupleSpecification.coupleStatusEquals(status);


        Specification<Couple> specification = Specification.where(memberFilter)
                .and(nameFilter)
                .and(statusFilter);

        Page<Couple> results =  coupleRepository.findAll(specification, page);

        // Devolver los resultados como DTO
        return results.map(CoupleDto::from);
    }

    // Solo usuarios autenticados
    public CoupleDto findCoupleByUuid(UUID uuid) throws CoupleNotFoundException {
        return coupleRepository
                .findById(uuid)
                .map(CoupleDto::from)
                .orElseThrow( () -> new CoupleNotFoundException(uuid) );
    }

    // Solo usuarios autenticados
    @Transactional
    public CoupleDto insertCouple(CreateCoupleDto couple) throws PersonNotFoundException, CoupleAlreadyExistsException, InvalidCoupleSizeException {
        // Obtener únicamente los miembros diferentes de la pareja
        List<UUID> members = couple.members().stream().distinct().toList();

        // Comprobar que la pareja está formada por dos integrantes
        if(members.size() != 2) {
            throw new InvalidCoupleSizeException(members);
        }

        // Buscar las Personas integrantes de la pareja
        Person personA = personRepository.findById(members.get(0))
                .orElseThrow( () -> new PersonNotFoundException(members.get(0)));
        Person personB = personRepository.findById(members.get(1))
                .orElseThrow( () -> new PersonNotFoundException(members.get(1)));

        // Crear el objeto Couple a partir de los parámetros
        Couple newCouple = new Couple();
        newCouple.setStatus(couple.status());      // No hace falta realizar la comprobación porque solo se reciben valores válidos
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
            return CoupleDto.from(createdCouple);
        }
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public CoupleDto updateCouple(UUID uuid, List<Map<String, Object>> changes) throws CoupleNotFoundException, UnsupportedPatchPathException, InvalidEnumStateException, InvalidDateException {
        // Buscar la pareja en la base de datos
        Couple couple = coupleRepository.findById(uuid).orElseThrow( () -> new CoupleNotFoundException(uuid) );

        // Comprobar que no haya ninguna operación que no sea válida
        List<String> validPaths = List.of("/status", "/endDate", "/startDate");
        List<String> invalidPaths = JsonPatchValidation.validatePaths(validPaths, changes);
        List<List<String>> invalidStates = JsonPatchValidation.validateState(changes, CoupleState.class, "/status");
        List<List<String>> invalidDates = JsonPatchValidation.validateDates(changes, List.of("/startDate", "/endDate"));

        // Si hay algún invalid path, lanzar una excepción
        if(!invalidPaths.isEmpty()){
            throw new UnsupportedPatchPathException(invalidPaths, validPaths);
        }

        // Si hay algún estado inválido, lanzar una excepción
        if(!invalidStates.isEmpty()){
            throw new InvalidEnumStateException(invalidStates, Stream.of(CoupleState.values()).map(CoupleState::name).toList());
        }

        // Si hay alguna fecha inválida, lanzar una excepción
        if(!invalidDates.isEmpty()){
            throw new InvalidDateException(invalidDates);
        }

        // Convertir la pareja a su DTO, ya que solo los campos del DTO se pueden modificar
        CoupleDto coupleDto = CoupleDto.from(couple);

        // Aplicar todos los cambios pasados por JSON Patch
        JsonNode node = mapper.convertValue(coupleDto, JsonNode.class);
        JsonNode patched = patchUtils.applyPatch(node, changes);

        // Convertir el JSON Node de vuelta a DTO
        CoupleDto updatedDto = mapper.convertValue(patched, CoupleDto.class);

        // Aplicar los cambios del DTO a la pareja de la BD. Solo puede cambiar el status
        couple.setStatus(updatedDto.status());
        couple.setStartDate(updatedDto.startDate());
        couple.setEndDate(updatedDto.endDate());

        // Actualizar el valor de la pareja en la BD
        return CoupleDto.from(coupleRepository.save(couple));
    }
}
