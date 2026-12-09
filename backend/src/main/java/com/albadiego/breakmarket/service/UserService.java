package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.UserDto;
import com.albadiego.breakmarket.exceptions.*;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.UserRepository;
import com.albadiego.breakmarket.security.Auth0Claims;
import com.albadiego.breakmarket.utils.enums.UserRole;
import com.albadiego.breakmarket.utils.patch.JsonPatchValidation;
import com.albadiego.breakmarket.utils.specifications.UserSpecification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@AllArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("isAuthenticated()")
public class UserService {
    private final UserRepository userRepository;
    private final ObjectMapper mapper;
    private final PatchUtils patchUtils;

    @PreAuthorize("hasRole('ADMIN')")
    public Page<UserDto> findAllUsers(String username, Pageable page) {
        // Crear el filtro de personas por nombre
        Specification<User> usernameFilter = UserSpecification.userUsernameEquals(username);

        Specification<User> specification = Specification.where(usernameFilter);

        Page<User> results = userRepository.findAll(specification, page);

        // Devolver los resultados como DTO
        return results.map(UserDto::from);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public UserDto findUserByUuid(UUID uuid) throws UserNotFoundException {
        return userRepository
                .findById(uuid)
                .map(UserDto::from)
                .orElseThrow( () -> new UserNotFoundException(uuid) );
    }

    public UserDto currentUser(Jwt principal) {
        String sub = Auth0Claims.requireSubject(principal);
        String email = Auth0Claims.requireVerifiedEmail(principal);
        return userRepository.findBySub(sub)
                .map(UserDto::from)
                .orElseGet(() -> syncOAuthUser(
                        sub,
                        email,
                        principal.getClaimAsString("https://breakmarket-api/name"),
                        principal.getClaimAsString("https://breakmarket-api/nickname"),
                        Auth0Claims.requireRole(principal)));
    }

    // Solo usuarios autenticados
    @Transactional
    public UserDto syncOAuthUser(String sub, String email, String name, String preferredUsername, UserRole role) {
        if (sub == null || sub.isBlank()) {
            throw new IllegalArgumentException("The OAuth provider did not return an valid subject claim");
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("The OAuth provider did not return an email address");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        int separator = normalizedEmail.indexOf('@');
        if (separator <= 0 || separator == normalizedEmail.length() - 1) {
            throw new IllegalArgumentException("The OAuth provider returned an invalid email address");
        }

        if (role == null) {
            throw new IllegalArgumentException("A valid Auth0 role is required");
        }

        User user = userRepository.findBySub(sub)
                .orElseGet(User::new);
        user.setEmail(normalizedEmail);
        user.setSub(sub);
        user.setFullName(name == null || name.isBlank() ? normalizedEmail : name.trim());
        user.setUsername(uniqueUsername(preferredUsername, normalizedEmail, user.getUuid()));
        user.setRole(role);
        return UserDto.from(userRepository.save(user));
    }

    private String uniqueUsername(String preferredUsername, String email, UUID currentUserUuid) {
        String base = preferredUsername == null || preferredUsername.isBlank()
                ? email.substring(0, email.indexOf('@'))
                : preferredUsername;
        base = base.trim().replaceAll("[^A-Za-z0-9._-]", "-")
                .replaceAll("^[._-]+|[._-]+$", "");
        if (base.isBlank()) {
            base = "user";
        }
        base = base.substring(0, Math.min(base.length(), 50));

        String candidate = base;
        int suffix = 2;
        while (userRepository.findByUsername(candidate)
                .filter(existing -> !existing.getUuid().equals(currentUserUuid))
                .isPresent()) {
            String suffixText = "-" + suffix++;
            candidate = base.substring(0, Math.min(base.length(), 50 - suffixText.length())) + suffixText;
        }
        return candidate;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAuthorization.authorize(authentication.principal, #uuid)")
    public UserDto updateUser(UUID uuid, List<Map<String, Object>> changes) throws UserNotFoundException, UnsupportedPatchPathException {
        // Buscar el usuario en la base de datos
        User user = userRepository.findById(uuid).orElseThrow( () -> new UserNotFoundException(uuid) );

        // Validar que las operaciones sean válidas
        List<String> validPaths = List.of("/fullName");
        List<String> invalidPaths = JsonPatchValidation.validatePaths(validPaths, changes);

        // Si hay algún invalid path, lanzar una excepción
        if(!invalidPaths.isEmpty()){
            throw new UnsupportedPatchPathException(invalidPaths, validPaths);
        }

        // Convertir el usuario a su DTO
        UserDto userDto = UserDto.from(user);

        // Aplicar todos los cambios pasados por JSON Patch
        JsonNode patched = patchUtils.applyPatch(mapper.convertValue(userDto, JsonNode.class), changes);

        // Convertir el JSON Node de vuelta al DTO
        User updated = mapper.convertValue(patched, User.class);

        user.setFullName(updated.getFullName());

        // Actualizar el valor del usuario en la BD
        return UserDto.from(userRepository.save(user));
    }

    public UUID getUserFromSub(String sub) throws UserSubNotFoundException {
        User user = userRepository.findBySub(sub).orElseThrow(() -> new UserSubNotFoundException(sub));
        return user.getUuid();
    }
}
