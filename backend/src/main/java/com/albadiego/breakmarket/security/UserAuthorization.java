package com.albadiego.breakmarket.security;

import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.EvidenceRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import lombok.AllArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.PermissionEvaluator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Component("userAuthorization")
@RequiredArgsConstructor()
public class UserAuthorization {
    private final UserRepository userRepository;
    private final EvidenceRepository evidenceRepository;
    public boolean authorize(
            Jwt principal,
            UUID uuid
    ) {
        // Obtener el identificador a partir del JWT
         String sub = principal.getSubject();
        if(sub == null) {
            return false;
        }

        // Obtener el UUID del usuario a partir del sub de su claim
        Optional<User> user = userRepository.findBySub(sub);
        if(user.isEmpty()) {
            return false;
        }
        else {
            // Comprobar que el UUID del usuario coincide con el proporcionado
            User currentUser = user.get();
            return uuid.equals(currentUser.getUuid());
        }
    }

    public boolean authorizeEvidenceDelete(
            Jwt principal,
            UUID evidenceUUID
    ) {
        // Obtener el identificador a partir del JWT
        String sub = principal.getSubject();
        if(sub == null) {
            return false;
        }

        // Obtener el UUID del usuario a partir del sub de su claim
        Optional<User> user = userRepository.findBySub(sub);
        if(user.isEmpty()) {
            return false;
        }
        else {
            // Obtener el UUID del creador de la prueba
            Optional<User> evidenceAuthor = evidenceRepository.findByUuid(evidenceUUID);
            if(evidenceAuthor.isEmpty()) {
                return false;
            }
            else{
                // Comprobar que el UUID del usuario coincide con el proporcionado
                User currentUser = user.get();
                User author = evidenceAuthor.get();
                return author.getUuid().equals(currentUser.getUuid());
            }
        }
    }
}
