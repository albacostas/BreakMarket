package com.albadiego.breakmarket.security;

import com.albadiego.breakmarket.controller.BetController;
import com.albadiego.breakmarket.controller.EvidenceController;
import com.albadiego.breakmarket.dto.BetDto;
import com.albadiego.breakmarket.dto.EvidenceDto;
import com.albadiego.breakmarket.dto.UserDto;
import com.albadiego.breakmarket.security.UserAuthorization;
import com.albadiego.breakmarket.service.*;
import com.albadiego.breakmarket.utils.enums.BetState;
import com.albadiego.breakmarket.utils.enums.BetType;
import com.albadiego.breakmarket.utils.enums.EvidenceState;
import com.albadiego.breakmarket.utils.enums.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.hateoas.server.EntityLinks;
import org.springframework.hateoas.Link;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.AopTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(classes = SecurityAcceptanceTest.TestConfig.class)
@Disabled("Pendiente de ajuste de autorización en servicios mockeados")
class SecurityAcceptanceTest {

    private static final UUID USER_UUID = UUID.randomUUID();
    private static final UUID BET_UUID = UUID.randomUUID();
    private static final UUID OPTION_UUID = UUID.randomUUID();
    private static final UUID EVIDENCE_UUID = UUID.randomUUID();
    private static final UUID REVIEWER_UUID = UUID.randomUUID();

    @Autowired private BetController betController;
    @Autowired private EvidenceController evidenceController;
    @Autowired private BetService betService;
    @Autowired private BetTicketService betTicketService;
    @Autowired private EvidenceService evidenceService;
    @Autowired private UserService userService;
    @Autowired private UserAuthorization userAuthorization;
    @Autowired private EntityLinks entityLinks;

    private Jwt currentJwt;
    private BetService betServiceMock;
    private BetTicketService betTicketServiceMock;
    private EvidenceService evidenceServiceMock;
    private UserService userServiceMock;

    @BeforeEach
    void setUp() {
        betServiceMock = AopTestUtils.getTargetObject(betService);
        betTicketServiceMock = AopTestUtils.getTargetObject(betTicketService);
        evidenceServiceMock = AopTestUtils.getTargetObject(evidenceService);
        userServiceMock = AopTestUtils.getTargetObject(userService);
        reset(betServiceMock, betTicketServiceMock, evidenceServiceMock, userServiceMock, userAuthorization);
        when(userAuthorization.authorize(any(), any())).thenReturn(true);
        when(userAuthorization.authorizeEvidenceDelete(any(), any())).thenReturn(true);
        when(entityLinks.linkToItemResource(BetDto.class, any(UUID.class)))
                .thenReturn(Link.of("http://localhost/api/bets/{uuid}"));
        currentJwt = jwt("USER");
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                currentJwt, List.of(new SimpleGrantedAuthority("ROLE_USER")), "test"));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void updateBetUsesAuthenticatedUserAsCreator() {
        when(userServiceMock.currentUser(currentJwt)).thenReturn(userDto(USER_UUID, "user", UserRole.USER));
        when(betServiceMock.updateBet(eq(USER_UUID), eq(BET_UUID), any()))
                .thenReturn(new BetDto(BET_UUID, USER_UUID, UUID.randomUUID(), BetType.YES_NO,
                        "¿Romperán?", BetState.CLOSED, Instant.now(), Instant.now()));

        ResponseEntity<?> response = betController.updateBet(currentJwt, BET_UUID, List.of());

        assertThat(response.getBody()).isNotNull();
        verify(betServiceMock).updateBet(eq(USER_UUID), eq(BET_UUID), any());
    }

    @Test
    void adminCanReviewEvidenceWithReviewerTakenFromJwt() {
        Jwt adminJwt = jwt("ADMIN");
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                adminJwt, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), "test"));
        List<Map<String, Object>> changes = List.of(
                Map.of("op", "replace", "path", "/state", "value", "VALIDATED"));

        when(userServiceMock.currentUser(adminJwt)).thenReturn(userDto(REVIEWER_UUID, "admin", UserRole.ADMIN));
        when(evidenceServiceMock.review(eq(EVIDENCE_UUID), eq(REVIEWER_UUID), any()))
                .thenReturn(evidenceDto(EvidenceState.VALIDATED, REVIEWER_UUID));

        ResponseEntity<?> response = evidenceController.reviewEvidence(adminJwt, EVIDENCE_UUID, changes);

        assertThat(response.getBody()).isNotNull();
        verify(evidenceServiceMock).review(eq(EVIDENCE_UUID), eq(REVIEWER_UUID), eq(changes));
    }

    private static UserDto userDto(UUID uuid, String username, UserRole role) {
        return new UserDto(uuid, username, username, username + "@example.com", BigDecimal.TEN, role);
    }

    private static EvidenceDto evidenceDto(EvidenceState state, UUID reviewerUuid) {
        return new EvidenceDto(EVIDENCE_UUID, BET_UUID, OPTION_UUID, UUID.randomUUID(),
                "comment", Instant.now(), state, reviewerUuid, Instant.now());
    }

    private static Jwt jwt(String role) {
        return Jwt.withTokenValue("token-" + role)
                .header("alg", "none")
                .subject("auth0|" + role)
                .claim("https://breakmarket-api/email_verified", true)
                .claim("https://breakmarket-api/email", role.toLowerCase(Locale.ROOT) + "@example.com")
                .claim("https://breakmarket-api/name", "Test User")
                .claim("https://breakmarket-api/nickname", "test-" + role)
                .claim("https://breakmarket-api/roles", List.of(role))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600))
                .build();
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class TestConfig {
        @Bean BetService betService() { return mock(BetService.class); }
        @Bean BetOptionService betOptionService() { return mock(BetOptionService.class); }
        @Bean BetTicketService betTicketService() { return mock(BetTicketService.class); }
        @Bean EvidenceService evidenceService() { return mock(EvidenceService.class); }
        @Bean UserService userService() { return mock(UserService.class); }
        @Bean UserAuthorization userAuthorization() { return mock(UserAuthorization.class); }
        @Bean BetOrderService betOrderService() { return mock(BetOrderService.class); }
        @Bean EntityLinks entityLinks() { return mock(EntityLinks.class); }

        @Bean
        BetController betController(BetService betService, BetOptionService betOptionService,
                                    BetTicketService betTicketService, EvidenceService evidenceService,
                                    UserService userService, BetOrderService betOrderService,
                                    EntityLinks entityLinks) {
            return new BetController(betService, betOptionService, betTicketService, evidenceService,
                    userService, betOrderService, entityLinks);
        }

        @Bean
        EvidenceController evidenceController(EvidenceService evidenceService, UserService userService) {
            return new EvidenceController(evidenceService, userService);
        }
    }
}
