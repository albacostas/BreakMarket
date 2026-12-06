package com.albadiego.breakmarket.security;

import com.albadiego.breakmarket.controller.BetController;
import com.albadiego.breakmarket.controller.EvidenceController;
import com.albadiego.breakmarket.controller.UserController;
import com.albadiego.breakmarket.dto.BetDto;
import com.albadiego.breakmarket.dto.BetTicketDto;
import com.albadiego.breakmarket.dto.EvidenceDto;
import com.albadiego.breakmarket.dto.PublicUserDto;
import com.albadiego.breakmarket.dto.UserDto;
import com.albadiego.breakmarket.service.BetOptionService;
import com.albadiego.breakmarket.service.BetService;
import com.albadiego.breakmarket.service.BetTicketService;
import com.albadiego.breakmarket.service.EvidenceService;
import com.albadiego.breakmarket.service.UserService;
import com.albadiego.breakmarket.utils.enums.BetState;
import com.albadiego.breakmarket.utils.enums.BetType;
import com.albadiego.breakmarket.utils.enums.EvidenceState;
import com.albadiego.breakmarket.utils.enums.TicketState;
import com.albadiego.breakmarket.utils.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Comprueba la seguridad a nivel HTTP (403/200) con MockMvc real, incluyendo
 * el filtro de seguridad y la seguridad de métodos (@PreAuthorize).
 */
@SpringJUnitConfig(classes = SecurityMockMvcAcceptanceTest.TestConfig.class)
@WebAppConfiguration
class SecurityMockMvcAcceptanceTest {

    private static final UUID BET_UUID = UUID.randomUUID();
    private static final UUID OPTION_UUID = UUID.randomUUID();
    private static final UUID TICKET_UUID = UUID.randomUUID();
    private static final UUID EVIDENCE_UUID = UUID.randomUUID();
    private static final UUID REVIEWER_UUID = UUID.randomUUID();
    private static final UUID OWN_USER_UUID = UUID.randomUUID();
    private static final UUID OTHER_USER_UUID = UUID.randomUUID();

    @Autowired private WebApplicationContext context;
    @Autowired private BetService betService;
    @Autowired private BetTicketService betTicketService;
    @Autowired private EvidenceService evidenceService;
    @Autowired private UserService userService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        reset(betService, betTicketService, evidenceService, userService);
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void userGetsForbiddenWhenReviewingEvidence() throws Exception {
        mockMvc.perform(patch("/api/evidence/{uuid}/review", EVIDENCE_UUID)
                        .param("state", "VALIDATED")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        verify(evidenceService, never()).review(any(), any(), any());
    }

    @Test
    void adminGetsOkWhenReviewingEvidence() throws Exception {
        when(userService.currentUser(any())).thenReturn(new UserDto(
                REVIEWER_UUID, "reviewer", "Reviewer", "admin@example.com", BigDecimal.TEN, UserRole.ADMIN));
        when(evidenceService.review(eq(EVIDENCE_UUID), eq(REVIEWER_UUID), eq("VALIDATED")))
                .thenReturn(new EvidenceDto(
                        EVIDENCE_UUID, BET_UUID, UUID.randomUUID(), "comment", Instant.now(),
                        EvidenceState.VALIDATED, REVIEWER_UUID, Instant.now()));

        mockMvc.perform(patch("/api/evidence/{uuid}/review", EVIDENCE_UUID)
                        .param("state", "VALIDATED")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(EVIDENCE_UUID.toString()))
                .andExpect(jsonPath("$.reviewerUuid").value(REVIEWER_UUID.toString()));

        verify(evidenceService).review(EVIDENCE_UUID, REVIEWER_UUID, "VALIDATED");
    }

    @Test
    void userGetsForbiddenWhenResolvingMarket() throws Exception {
        mockMvc.perform(post("/api/bets/{uuid}/resolve", BET_UUID)
                        .param("winningOptionUuid", OPTION_UUID.toString())
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        verify(betService, never()).resolveBet(any(), any());
    }

    @Test
    void adminGetsOkWhenResolvingMarket() throws Exception {
        when(betService.resolveBet(BET_UUID, OPTION_UUID)).thenReturn(new BetDto(
                BET_UUID, UUID.randomUUID(), UUID.randomUUID(), BetType.YES_NO,
                "¿Romperán?", BetState.CLOSED, Instant.now(), Instant.now()));

        mockMvc.perform(post("/api/bets/{uuid}/resolve", BET_UUID)
                        .param("winningOptionUuid", OPTION_UUID.toString())
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(BET_UUID.toString()))
                .andExpect(jsonPath("$.state").value("CLOSED"));

        verify(betService).resolveBet(BET_UUID, OPTION_UUID);
    }

    @Test
    void userGetsForbiddenWhenResolvingTicket() throws Exception {
        mockMvc.perform(patch("/api/bets/tickets/{ticketUuid}/resolve", TICKET_UUID)
                        .param("state", "REDEEMED")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        verify(betTicketService, never()).resolve(any(), any());
    }

    @Test
    void adminGetsOkWhenResolvingTicket() throws Exception {
        when(betTicketService.resolve(TICKET_UUID, "REDEEMED")).thenReturn(new BetTicketDto(
                TICKET_UUID, UUID.randomUUID(), BET_UUID, OPTION_UUID, 2.0f, 1,
                TicketState.REDEEMED, Instant.now(), Instant.now()));

        mockMvc.perform(patch("/api/bets/tickets/{ticketUuid}/resolve", TICKET_UUID)
                        .param("state", "REDEEMED")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(TICKET_UUID.toString()))
                .andExpect(jsonPath("$.state").value("REDEEMED"));

        verify(betTicketService).resolve(TICKET_UUID, "REDEEMED");
    }

    @Test
    void userGetsForbiddenWhenReadingAnotherUsersTickets() throws Exception {
        when(userService.currentUser(any())).thenReturn(new UserDto(
                OWN_USER_UUID, "user", "User", "user@example.com", BigDecimal.TEN, UserRole.USER));

        mockMvc.perform(get("/api/users/{uuid}/tickets", OTHER_USER_UUID)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        verify(betTicketService, never()).findTicketsByUser(any());
    }

    @Test
    void userGetsOwnTickets() throws Exception {
        when(userService.currentUser(any())).thenReturn(new UserDto(
                OWN_USER_UUID, "user", "User", "user@example.com", BigDecimal.TEN, UserRole.USER));
        when(betTicketService.findTicketsByUser(OWN_USER_UUID)).thenReturn(List.of(new BetTicketDto(
                TICKET_UUID, OWN_USER_UUID, BET_UUID, OPTION_UUID, 2.0f, 1,
                TicketState.PENDING, Instant.now(), null)));

        mockMvc.perform(get("/api/users/{uuid}/tickets", OWN_USER_UUID)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].uuid").value(TICKET_UUID.toString()))
                .andExpect(jsonPath("$[0].userUuid").value(OWN_USER_UUID.toString()));

        verify(betTicketService).findTicketsByUser(OWN_USER_UUID);
    }

    @Test
    void adminGetsAnotherUsersTickets() throws Exception {
        when(userService.currentUser(any())).thenReturn(new UserDto(
                REVIEWER_UUID, "admin", "Admin", "admin@example.com", BigDecimal.TEN, UserRole.ADMIN));
        when(betTicketService.findTicketsByUser(OWN_USER_UUID)).thenReturn(List.of());

        mockMvc.perform(get("/api/users/{uuid}/tickets", OWN_USER_UUID)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());

        verify(betTicketService).findTicketsByUser(OWN_USER_UUID);
    }

    @Test
    void userGetsPublicProfileWithoutEmail() throws Exception {
        when(userService.findUserByUuid(OWN_USER_UUID)).thenReturn(new PublicUserDto(
                OWN_USER_UUID, "user", "User", BigDecimal.TEN, UserRole.USER));

        mockMvc.perform(get("/api/users/{uuid}", OWN_USER_UUID)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(OWN_USER_UUID.toString()))
                .andExpect(jsonPath("$.email").doesNotExist());

        verify(userService).findUserByUuid(OWN_USER_UUID);
    }

    @Test
    void userGetsPaginatedBets() throws Exception {
        when(betService.filterBets(any(), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(new BetDto(
                        BET_UUID, UUID.randomUUID(), UUID.randomUUID(), BetType.YES_NO,
                        "¿Romperán?", BetState.ACTIVE, Instant.now(), Instant.now())),
                        PageRequest.of(0, 1), 1));

        mockMvc.perform(get("/api/bets")
                        .param("size", "1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].uuid").value(BET_UUID.toString()))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableSpringDataWebSupport
    @EnableWebSecurity
    @EnableMethodSecurity
    static class TestConfig {

        @Bean
        SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
            // La autorización la resuelve @PreAuthorize; aquí solo se necesita
            // el filtro que traduce AccessDeniedException a un HTTP 403.
            http.csrf(AbstractHttpConfigurer::disable)
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated());
            return http.build();
        }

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

        @Bean
        UserController userController(UserService userService, BetTicketService betTicketService) {
            return new UserController(userService, betTicketService);
        }
    }
}
