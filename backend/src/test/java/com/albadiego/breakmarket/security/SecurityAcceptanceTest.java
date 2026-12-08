package com.albadiego.breakmarket.security;

import com.albadiego.breakmarket.dto.EvidenceDto;
import com.albadiego.breakmarket.dto.UserDto;
import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.Evidence;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.BetOptionRepository;
import com.albadiego.breakmarket.repository.BetOrderRepository;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.BetTicketRepository;
import com.albadiego.breakmarket.repository.EvidenceRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import com.albadiego.breakmarket.service.EvidenceService;
import com.albadiego.breakmarket.service.PatchUtils;
import com.albadiego.breakmarket.service.UserService;
import com.albadiego.breakmarket.utils.enums.EvidenceState;
import com.albadiego.breakmarket.utils.enums.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas de aceptación de la seguridad de métodos ({@code @PreAuthorize} /
 * {@code @PostAuthorize}) con un contexto Spring real.
 *
 * <p>A diferencia de la versión anterior, los servicios no están mockeados: se
 * instancian de verdad y sus repositorios son mocks, de forma que Spring Security
 * crea los proxies AOP y evalúa realmente las anotaciones de autorización. Cada
 * caso comprueba que un {@code USER} recibe {@link AccessDeniedException} y que
 * un {@code ADMIN} puede ejecutar la operación.</p>
 */
@SpringJUnitConfig(classes = SecurityAcceptanceTest.TestConfig.class)
class SecurityAcceptanceTest {

    private static final UUID ADMIN_UUID = UUID.randomUUID();
    private static final UUID AUTHOR_UUID = UUID.randomUUID();
    private static final UUID BET_UUID = UUID.randomUUID();
    private static final UUID OPTION_UUID = UUID.randomUUID();
    private static final UUID EVIDENCE_UUID = UUID.randomUUID();

    @Autowired private EvidenceService evidenceService;
    @Autowired private UserService userService;

    @Autowired private EvidenceRepository evidenceRepository;
    @Autowired private UserRepository userRepository;

    private User admin;
    private User author;

    @BeforeEach
    void setUp() {
        reset(evidenceRepository, userRepository);

        admin = user(ADMIN_UUID, "admin", UserRole.ADMIN);
        author = user(AUTHOR_UUID, "author", UserRole.USER);

        when(userRepository.findById(ADMIN_UUID)).thenReturn(Optional.of(admin));
        when(userRepository.findById(AUTHOR_UUID)).thenReturn(Optional.of(author));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void userCannotListAllEvidence() {
        authenticate("USER", "user@example.com");

        assertThatThrownBy(() -> evidenceService.findAll(
                null, null, null, null, null, null, PageRequest.of(0, 10)))
                .isInstanceOf(AccessDeniedException.class);

        verify(evidenceRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void adminCanListAllEvidence() {
        authenticate("ADMIN", "admin@example.com");
        Page<Evidence> emptyPage = new PageImpl<>(List.of());
        when(evidenceRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(emptyPage);

        Page<EvidenceDto> result = evidenceService.findAll(
                null, null, null, null, null, null, PageRequest.of(0, 10));

        assertThat(result).isEmpty();
        verify(evidenceRepository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void userCannotReviewEvidence() {
        authenticate("USER", "user@example.com");

        assertThatThrownBy(() -> evidenceService.review(
                EVIDENCE_UUID, AUTHOR_UUID, stateChanges(EvidenceState.NOT_ACCEPTED)))
                .isInstanceOf(AccessDeniedException.class);

        verify(evidenceRepository, never()).findById(any());
    }

    @Test
    void adminCanReviewEvidence() {
        authenticate("ADMIN", "admin@example.com");
        Evidence evidence = pendingEvidence();

        when(evidenceRepository.findById(EVIDENCE_UUID)).thenReturn(Optional.of(evidence));
        when(evidenceRepository.save(any(Evidence.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        EvidenceDto result = evidenceService.review(
                EVIDENCE_UUID, ADMIN_UUID, stateChanges(EvidenceState.NOT_ACCEPTED));

        assertThat(result.uuid()).isEqualTo(EVIDENCE_UUID);
        assertThat(result.state()).isEqualTo(EvidenceState.NOT_ACCEPTED);
        assertThat(result.reviewerUuid()).isEqualTo(ADMIN_UUID);
        assertThat(result.reviewedDate()).isNotNull();
        verify(evidenceRepository).save(evidence);
    }

    @Test
    void userCannotDeleteAnotherUsersEvidence() {
        authenticate("USER", "user@example.com");
        when(userRepository.findBySub("auth0|user")).thenReturn(Optional.of(user(
                UUID.randomUUID(), "user", UserRole.USER)));
        when(evidenceRepository.findById(EVIDENCE_UUID)).thenReturn(Optional.of(pendingEvidence()));

        assertThatThrownBy(() -> evidenceService.delete(EVIDENCE_UUID))
                .isInstanceOf(AccessDeniedException.class);

        verify(evidenceRepository, never()).delete(any(Evidence.class));
    }

    @Test
    void userCannotReadUserDetails() {
        authenticate("USER", "user@example.com");

        assertThatThrownBy(() -> userService.findUserByUuid(AUTHOR_UUID))
                .isInstanceOf(AccessDeniedException.class);

        verify(userRepository, never()).findById(any());
    }

    @Test
    void adminCanReadUserDetails() {
        authenticate("ADMIN", "admin@example.com");

        UserDto result = userService.findUserByUuid(AUTHOR_UUID);

        assertThat(result.uuid()).isEqualTo(AUTHOR_UUID);
        assertThat(result.username()).isEqualTo("author");
        verify(userRepository).findById(AUTHOR_UUID);
    }

    private Evidence pendingEvidence() {
        Bet bet = new Bet();
        bet.setUuid(BET_UUID);

        BetOption option = new BetOption();
        option.setUuid(OPTION_UUID);
        option.setBet(bet);

        Evidence evidence = new Evidence();
        evidence.setUuid(EVIDENCE_UUID);
        evidence.setBet(bet);
        evidence.setOption(option);
        evidence.setAuthor(author);
        evidence.setComment("prueba de aceptación");
        evidence.setSubmittedDate(Instant.now());
        evidence.setState(EvidenceState.PENDING);
        return evidence;
    }

    private static List<Map<String, Object>> stateChanges(EvidenceState state) {
        return List.of(Map.of("op", "replace", "path", "/state", "value", state.name()));
    }

    private static User user(UUID uuid, String username, UserRole role) {
        User user = new User();
        user.setUuid(uuid);
        user.setSub("auth0|" + username);
        user.setUsername(username);
        user.setFullName("Test " + username);
        user.setEmail(username + "@example.com");
        user.setCoins(BigDecimal.TEN);
        user.setRole(role);
        return user;
    }

    private static void authenticate(String role, String email) {
        Jwt jwt = Jwt.withTokenValue("token-" + role)
                .header("alg", "none")
                .subject("auth0|" + role.toLowerCase())
                .claim("https://breakmarket-api/email_verified", true)
                .claim("https://breakmarket-api/email", email)
                .claim("https://breakmarket-api/roles", List.of(role))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600))
                .build();

        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role)), "test"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class TestConfig {

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        PatchUtils patchUtils(ObjectMapper mapper) {
            return new PatchUtils(mapper);
        }

        @Bean
        UserRepository userRepository() {
            return mock(UserRepository.class);
        }

        @Bean
        EvidenceRepository evidenceRepository() {
            return mock(EvidenceRepository.class);
        }

        @Bean
        BetRepository betRepository() {
            return mock(BetRepository.class);
        }

        @Bean
        BetOptionRepository betOptionRepository() {
            return mock(BetOptionRepository.class);
        }

        @Bean
        BetTicketRepository betTicketRepository() {
            return mock(BetTicketRepository.class);
        }

        @Bean
        BetOrderRepository betOrderRepository() {
            return mock(BetOrderRepository.class);
        }

        @Bean
        UserAuthorization userAuthorization(UserRepository userRepository,
                                           EvidenceRepository evidenceRepository,
                                           BetOrderRepository betOrderRepository) {
            return new UserAuthorization(userRepository, evidenceRepository, betOrderRepository);
        }

        @Bean
        UserService userService(UserRepository userRepository, ObjectMapper mapper,
                                PatchUtils patchUtils) {
            return new UserService(userRepository, mapper, patchUtils);
        }

        @Bean
        EvidenceService evidenceService(EvidenceRepository evidenceRepository,
                                        BetRepository betRepository,
                                        UserRepository userRepository,
                                        BetOptionRepository betOptionRepository,
                                        BetTicketRepository betTicketRepository,
                                        ObjectMapper mapper,
                                        PatchUtils patchUtils,
                                        ApplicationEventPublisher eventPublisher) {
            return new EvidenceService(evidenceRepository, betRepository, userRepository,
                    betOptionRepository, betTicketRepository, mapper, patchUtils, eventPublisher);
        }
    }
}
