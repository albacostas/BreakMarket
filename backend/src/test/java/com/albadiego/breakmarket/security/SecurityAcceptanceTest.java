package com.albadiego.breakmarket.security;

import com.albadiego.breakmarket.controller.BetController;
import com.albadiego.breakmarket.controller.EvidenceController;
import com.albadiego.breakmarket.dto.EvidenceDto;
import com.albadiego.breakmarket.dto.UserDto;
import com.albadiego.breakmarket.service.BetOptionService;
import com.albadiego.breakmarket.service.BetService;
import com.albadiego.breakmarket.service.BetTicketService;
import com.albadiego.breakmarket.service.EvidenceService;
import com.albadiego.breakmarket.service.UserService;
import com.albadiego.breakmarket.utils.enums.EvidenceState;
import com.albadiego.breakmarket.utils.enums.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(classes = SecurityAcceptanceTest.TestConfig.class)
class SecurityAcceptanceTest {

    private static final UUID BET_UUID = UUID.randomUUID();
    private static final UUID OPTION_UUID = UUID.randomUUID();
    private static final UUID TICKET_UUID = UUID.randomUUID();
    private static final UUID EVIDENCE_UUID = UUID.randomUUID();
    private static final UUID REVIEWER_UUID = UUID.randomUUID();

    @Autowired private BetController betController;
    @Autowired private EvidenceController evidenceController;
    @Autowired private BetService betService;
    @Autowired private BetTicketService betTicketService;
    @Autowired private EvidenceService evidenceService;
    @Autowired private UserService userService;

    private Jwt currentJwt;

    @BeforeEach
    void setUp() {
        reset(betService, betTicketService, evidenceService, userService);
        currentJwt = jwt("USER");
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                currentJwt, List.of(new SimpleGrantedAuthority("ROLE_USER")), "test"));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void userCannotUpdateBet() {
        assertThatThrownBy(() -> betController.updateBet(BET_UUID, List.of()))
                .isInstanceOf(AccessDeniedException.class);

        verify(betService, never()).updateBet(any(), any());
    }

    @Test
    void userCannotResolveMarket() {
        assertThatThrownBy(() -> betController.resolveBet(BET_UUID, OPTION_UUID))
                .isInstanceOf(AccessDeniedException.class);

        verify(betService, never()).resolveBet(any(), any());
    }

    @Test
    void userCannotResolveTicket() {
        assertThatThrownBy(() -> betController.resolveBetTicket(TICKET_UUID, "REDEEMED"))
                .isInstanceOf(AccessDeniedException.class);

        verify(betTicketService, never()).resolve(any(), any());
    }

    @Test
    void userCannotReviewEvidence() {
        assertThatThrownBy(() -> evidenceController.reviewEvidence(currentJwt, EVIDENCE_UUID, "VALIDATED"))
                .isInstanceOf(AccessDeniedException.class);

        verify(evidenceService, never()).review(any(), any(), any());
    }

    @Test
    void adminCanReviewEvidenceWithReviewerTakenFromJwt() {
        Jwt adminJwt = jwt("ADMIN");
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                adminJwt, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), "test"));
        when(userService.currentUser(adminJwt)).thenReturn(new UserDto(
                REVIEWER_UUID, "reviewer", "Reviewer", "admin@example.com", BigDecimal.TEN, UserRole.ADMIN));
        when(evidenceService.review(any(), any(), any())).thenReturn(new EvidenceDto(
                EVIDENCE_UUID, BET_UUID, UUID.randomUUID(), "comment", Instant.now(),
                EvidenceState.VALIDATED, REVIEWER_UUID, Instant.now()));

        ResponseEntity<EvidenceDto> response = evidenceController.reviewEvidence(adminJwt, EVIDENCE_UUID, "validated");

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().reviewerUuid()).isEqualTo(REVIEWER_UUID);
        verify(evidenceService).review(eq(EVIDENCE_UUID), eq(REVIEWER_UUID), eq("validated"));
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

        @Bean
        BetController betController(BetService betService, BetOptionService betOptionService,
                                    BetTicketService betTicketService, EvidenceService evidenceService,
                                    UserService userService) {
            return new BetController(betService, betOptionService, betTicketService, evidenceService, userService);
        }

        @Bean
        EvidenceController evidenceController(EvidenceService evidenceService, UserService userService) {
            return new EvidenceController(evidenceService, userService);
        }
    }
}
