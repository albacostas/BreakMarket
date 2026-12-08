package com.albadiego.breakmarket.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas unitarias HTTP del {@link RateLimitFilter} con MockMvc en modo
 * standalone (sin levantar el contexto de Spring).
 *
 * <p>Se usa un controlador de prueba muy pequeño y límites reducidos para que
 * las aserciones de 429 sean rápidas y deterministas.</p>
 */
class RateLimitFilterTest {

    private static final String RETRY_AFTER = RateLimitFilter.RETRY_AFTER_HEADER;

    /**
     * Construye un MockMvc que solo contiene el controlador dummy y el filtro
     * de rate limiting. Se crea un filtro nuevo en cada test para que los cubos
     * (estado en memoria) no se compartan entre pruebas.
     */
    private static MockMvc mockMvcWithLimit(int readPerMinute, int writePerMinute) {
        RateLimitFilter filter = new RateLimitFilter(readPerMinute, writePerMinute, new ObjectMapper());
        return MockMvcBuilders
                .standaloneSetup(new DummyController())
                .addFilters(filter)
                .build();
    }

    @Test
    void thirdConsecutiveReadIsRateLimited() throws Exception {
        MockMvc mockMvc = mockMvcWithLimit(2, 1);

        mockMvc.perform(get("/api/test")).andExpect(status().isOk());
        mockMvc.perform(get("/api/test")).andExpect(status().isOk());

        MvcResult limited = mockMvc.perform(get("/api/test"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(RETRY_AFTER, matchesPattern("\\d+")))
                .andExpect(jsonPath("$.status").value(429))
                .andReturn();

        String retryAfter = limited.getResponse().getHeader(RETRY_AFTER);
        assertThat(retryAfter).isNotNull();
        assertThat(Long.parseLong(retryAfter)).isPositive();
    }

    @Test
    void secondConsecutiveWriteIsRateLimited() throws Exception {
        MockMvc mockMvc = mockMvcWithLimit(2, 1);

        mockMvc.perform(post("/api/test")).andExpect(status().isOk());

        mockMvc.perform(post("/api/test"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(RETRY_AFTER, matchesPattern("\\d+")))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void excludedHealthPathIsNeverRateLimited() throws Exception {
        MockMvc mockMvc = mockMvcWithLimit(1, 1);

        // Se supera ampliamente el límite de lectura (1) y aun así no hay 429.
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/actuator/health"))
                    .andExpect(status().isOk());
        }

        // Las peticiones excluidas tampoco consumen cuota: una lectura normal
        // sigue teniendo disponible su única petición.
        mockMvc.perform(get("/api/test")).andExpect(status().isOk());
    }

    @RestController
    static class DummyController {

        @GetMapping("/api/test")
        String read() {
            return "ok";
        }

        @PostMapping("/api/test")
        String write() {
            return "ok";
        }

        @GetMapping("/actuator/health")
        String health() {
            return "UP";
        }
    }
}
