package com.albadiego.breakmarket.security;

import com.albadiego.breakmarket.model.Evidence;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.BetOrderRepository;
import com.albadiego.breakmarket.repository.EvidenceRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component("userAuthorization")
@RequiredArgsConstructor
public class UserAuthorization {
    private final UserRepository userRepository;
    private final EvidenceRepository evidenceRepository;
    private final BetOrderRepository betOrderRepository;

    public boolean authorize(
            Jwt principal,
            UUID uuid
    ) {
        // Obtener el identificador a partir del JWT
        if (principal == null || principal.getSubject() == null) {
            return false;
        }
        String sub = principal.getSubject();

        // Obtener el UUID del usuario a partir del sub de su claim
        Optional<User> user = userRepository.findBySub(sub);
        // Comprobar que el UUID del usuario coincide con el proporcionado
        return user.map(currentUser -> uuid.equals(currentUser.getUuid())).orElse(false);
    }

    public boolean authorizeEvidenceDelete(
            Jwt principal,
            UUID evidenceUUID
    ) {
        return authorizeEvidenceAuthor(principal, evidenceUUID);
    }

    public boolean authorizeEvidenceAuthor(
            Jwt principal,
            UUID evidenceUUID
    ) {
        if (principal == null || principal.getSubject() == null) {
            return false;
        }

        Optional<User> user = userRepository.findBySub(principal.getSubject());
        Optional<Evidence> evidence = evidenceRepository.findById(evidenceUUID);
        return user.isPresent()
                && evidence.isPresent()
                && evidence.get().getAuthor().getUuid().equals(user.get().getUuid());
    }

    public boolean authorizeOrderOwner(Jwt principal, UUID orderUUID) {
        if (principal == null || principal.getSubject() == null) {
            return false;
        }

        Optional<User> user = userRepository.findBySub(principal.getSubject());
        return user.isPresent() && betOrderRepository.findById(orderUUID)
                        .map(order -> order.getUser().getUuid().equals(user.get().getUuid()))
                        .orElse(false);
    }
}
