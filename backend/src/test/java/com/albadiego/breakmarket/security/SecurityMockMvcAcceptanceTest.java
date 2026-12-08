package com.albadiego.breakmarket.security;

import com.albadiego.breakmarket.controller.EvidenceController;
import com.albadiego.breakmarket.controller.UserController;
import com.albadiego.breakmarket.model.Bet;
import com.albadiego.breakmarket.model.BetOption;
import com.albadiego.breakmarket.model.BetTicket;
import com.albadiego.breakmarket.model.Evidence;
import com.albadiego.breakmarket.model.User;
import com.albadiego.breakmarket.repository.BetOptionRepository;
import com.albadiego.breakmarket.repository.BetOrderRepository;
import com.albadiego.breakmarket.repository.BetRepository;
import com.albadiego.breakmarket.repository.BetTicketRepository;
import com.albadiego.breakmarket.repository.EvidenceRepository;
import com.albadiego.breakmarket.repository.UserRepository;
import com.albadiego.breakmarket.service.BetOrderService;
import com.albadiego.breakmarket.service.BetTicketService;
import com.albadiego.breakmarket.service.EvidenceService;
import com.albadiego.breakmarket.service.ImageService;
import com.albadiego.breakmarket.service.PatchUtils;
import com.albadiego.breakmarket.service.UserService;
import com.albadiego.breakmarket.utils.enums.EvidenceState;
import com.albadiego.breakmarket.utils.enums.TicketState;
import com.albadiego.breakmarket.utils.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas HTTP de aceptación de seguridad con MockMvc y la cadena real de
 * filtros de Spring Security ({@code springSecurity()}).
 *
 * <p>Los servicios son reales y sus repositorios son mocks, por lo que las
 * anotaciones {@code @PreAuthorize} se evalúan a través de los proxies AOP. Se
 * cubre el 403 para {@code USER} y el 200 para {@code ADMIN} en endpoints
 * administrativos, además de la autorización por dueño de tickets.</p>
 */
@SpringJUnitConfig(classes = SecurityMockMvcAcceptanceTest.TestConfig.class)
@WebAppConfiguration
class SecurityMockMvcAcceptanceTest {

    private static final UUID ADMIN_UUID = UUID.randomUUID();
    private static final UUID USER_UUID = UUID.randomUUID();
    private static final UUID OTHER_USER_UUID = UUID.randomUUID();
    private static final UUID BET_UUID = UUID.randomUUID();
    private static final UUID OPTION_UUID = UUID.randomUUID();
    private static final UUID EVIDENCE_UUID = UUID.randomUUID();
    private static final UUID TICKET_UUID = UUID.randomUUID();

    @Autowired private WebApplicationContext context;

    @Autowired private EvidenceRepository evidenceRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BetTicketRepository betTicketRepository;

    private MockMvc mockMvc;
    private User user;
    private User admin;

    @BeforeEach
    void setUp() {
        reset(evidenceRepository, userRepository, betTicketRepository);

        user = user(USER_UUID, "user", "user@example.com", UserRole.USER);
        admin = user(ADMIN_UUID, "admin", "admin@example.com", UserRole.ADMIN);

        when(userRepository.findBySub("auth0|user")).thenReturn(Optional.of(user));
        when(userRepository.findBySub("auth0|admin")).thenReturn(Optional.of(admin));

        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void userGetsForbiddenWhenListingEvidence() throws Exception {
        mockMvc.perform(get("/api/evidence").with(userJwt()))
                .andExpect(status().isForbidden());

        verify(evidenceRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void adminGetsOkWhenListingEvidence() throws Exception {
        when(evidenceRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/evidence").with(adminJwt()))
                .andExpect(status().isOk());

        verify(evidenceRepository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void userGetsForbiddenWhenReviewingEvidence() throws Exception {
        mockMvc.perform(patch("/api/evidence/{uuid}", EVIDENCE_UUID)
                        .with(userJwt())
                        .contentType("application/json-patch+json")
                        .content(statePatch()))
                .andExpect(status().isForbidden());

        verify(evidenceRepository, never()).findById(any());
    }

    @Test
    void adminGetsOkWhenReviewingEvidence() throws Exception {
        Evidence evidence = pendingEvidence();
        when(userRepository.findById(ADMIN_UUID)).thenReturn(Optional.of(admin));
        when(evidenceRepository.findById(EVIDENCE_UUID)).thenReturn(Optional.of(evidence));
        when(evidenceRepository.save(any(Evidence.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(patch("/api/evidence/{uuid}", EVIDENCE_UUID)
                        .with(adminJwt())
                        .contentType("application/json-patch+json")
                        .content(statePatch()))
                .andExpect(status().isOk());

        verify(evidenceRepository).save(evidence);
    }

    @Test
    void userGetsForbiddenWhenReadingAnotherUsersTickets() throws Exception {
        mockMvc.perform(get("/api/users/{uuid}/tickets", OTHER_USER_UUID).with(userJwt()))
                .andExpect(status().isForbidden());

        verify(betTicketRepository, never()).findByUserUuid(any());
    }

    @Test
    void userGetsOwnTickets() throws Exception {
        BetTicket ticket = ticket();
        when(betTicketRepository.findByUserUuid(USER_UUID)).thenReturn(List.of(ticket));

        mockMvc.perform(get("/api/users/{uuid}/tickets", USER_UUID).with(userJwt()))
                .andExpect(status().isOk());

        verify(betTicketRepository).findByUserUuid(USER_UUID);
    }

    @Test
    void adminGetsAnotherUsersTickets() throws Exception {
        when(betTicketRepository.findByUserUuid(OTHER_USER_UUID)).thenReturn(List.of());

        mockMvc.perform(get("/api/users/{uuid}/tickets", OTHER_USER_UUID).with(adminJwt()))
                .andExpect(status().isOk());

        verify(betTicketRepository).findByUserUuid(OTHER_USER_UUID);
    }

    @Test
    void userGetsForbiddenWhenReadingUserDetails() throws Exception {
        mockMvc.perform(get("/api/users/{uuid}", USER_UUID).with(userJwt()))
                .andExpect(status().isForbidden());

        verify(userRepository, never()).findById(any());
    }

    @Test
    void adminGetsOkWhenReadingUserDetails() throws Exception {
        when(userRepository.findById(USER_UUID)).thenReturn(Optional.of(user));

        mockMvc.perform(get("/api/users/{uuid}", USER_UUID).with(adminJwt()))
                .andExpect(status().isOk());

        verify(userRepository).findById(USER_UUID);
    }

    private static String statePatch() {
        return """
                [{"op":"replace","path":"/state","value":"NOT_ACCEPTED"}]
                """;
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
        evidence.setAuthor(user);
        evidence.setComment("prueba de aceptación");
        evidence.setSubmittedDate(Instant.now());
        evidence.setState(EvidenceState.PENDING);
        return evidence;
    }

    private BetTicket ticket() {
        Bet bet = new Bet();
        bet.setUuid(BET_UUID);

        BetOption option = new BetOption();
        option.setUuid(OPTION_UUID);

        BetTicket ticket = new BetTicket();
        ticket.setUuid(TICKET_UUID);
        ticket.setUser(user);
        ticket.setBet(bet);
        ticket.setOption(option);
        ticket.setRate(2.0f);
        ticket.setQuantity(1);
        ticket.setState(TicketState.PENDING);
        ticket.setCreatedDate(Instant.now());
        return ticket;
    }

    private static User user(UUID uuid, String username, String email, UserRole role) {
        User user = new User();
        user.setUuid(uuid);
        user.setSub("auth0|" + username);
        user.setUsername(username);
        user.setFullName("Test " + username);
        user.setEmail(email);
        user.setCoins(BigDecimal.TEN);
        user.setRole(role);
        return user;
    }

    private static RequestPostProcessor userJwt() {
        return jwtFor("USER", "user@example.com", "auth0|user");
    }

    private static RequestPostProcessor adminJwt() {
        return jwtFor("ADMIN", "admin@example.com", "auth0|admin");
    }

    private static RequestPostProcessor jwtFor(String role, String email, String subject) {
        return jwt()
                .jwt(jwt -> jwt
                        .subject(subject)
                        .claim("https://breakmarket-api/email_verified", true)
                        .claim("https://breakmarket-api/email", email)
                        .claim("https://breakmarket-api/roles", List.of(role)))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableSpringDataWebSupport
    @EnableWebSecurity
    @EnableMethodSecurity
    static class TestConfig {

        @Bean
        SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(AbstractHttpConfigurer::disable)
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        PatchUtils patchUtils(ObjectMapper mapper) {
            return new PatchUtils(mapper);
        }

        @Bean
        ApplicationEventPublisher eventPublisher() {
            return mock(ApplicationEventPublisher.class);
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

        @Bean
        ImageService imageService() {
            return mock(ImageService.class);
        }

        @Bean
        BetTicketService betTicketService(BetRepository betRepository,
                                          UserRepository userRepository,
                                          BetOptionRepository betOptionRepository,
                                          BetTicketRepository betTicketRepository,
                                          ApplicationEventPublisher eventPublisher) {
            return new BetTicketService(betRepository, userRepository, betOptionRepository,
                    betTicketRepository, eventPublisher);
        }

        @Bean
        BetOrderService betOrderService(BetRepository betRepository,
                                        UserRepository userRepository,
                                        BetOptionRepository betOptionRepository,
                                        BetTicketRepository betTicketRepository,
                                        BetOrderRepository betOrderRepository) {
            return new BetOrderService(betRepository, userRepository, betOptionRepository,
                    betTicketRepository, betOrderRepository);
        }

        @Bean
        EvidenceController evidenceController(EvidenceService evidenceService,
                                              UserService userService,
                                              ImageService imageService) {
            return new EvidenceController(evidenceService, userService, imageService);
        }

        @Bean
        UserController userController(UserService userService,
                                      BetTicketService betTicketService,
                                      BetOrderService betOrderService) {
            return new UserController(userService, betTicketService, betOrderService);
        }
    }
}
