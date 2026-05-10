package com.example.demo.controller;

import com.example.demo.config.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TestController.class)
@Import(SecurityConfig.class)
class TestControllerTest {

    @Autowired
    MockMvc mockMvc;

    // Evita que o Spring tente contactar o Keycloak para buscar as chaves JWKS
    @MockBean
    JwtDecoder jwtDecoder;

    // -------------------------------------------------------------------------
    // /api/public — sem autenticação
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/public retorna 200 sem autenticação")
    void publicEndpoint_semToken_retorna200() throws Exception {
        mockMvc.perform(get("/api/public"))
                .andExpect(status().isOk())
                .andExpect(content().string("Endpoint publico funcionando.Oi tudo bem. "));
    }

    // -------------------------------------------------------------------------
    // /api/secure — sem autenticação
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/secure sem token retorna 401 Unauthorized")
    void secureEndpoint_semToken_retorna401() throws Exception {
        mockMvc.perform(get("/api/secure"))
                .andExpect(status().isUnauthorized());
    }

    // -------------------------------------------------------------------------
    // /api/secure — com JWT válido (mockado)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/secure com JWT válido retorna 200")
    void secureEndpoint_comJwtValido_retorna200() throws Exception {
        mockMvc.perform(get("/api/secure")
                        .with(jwt()))
                .andExpect(status().isOk())
                .andExpect(content().string("Endpoint protegido funcionando"));
    }

    @Test
    @DisplayName("GET /api/secure com JWT contendo sub e roles retorna 200")
    void secureEndpoint_comJwtComClaims_retorna200() throws Exception {
        mockMvc.perform(get("/api/secure")
                        .with(jwt()
                                .jwt(builder -> builder
                                        .subject("usuario-teste")
                                        .issuer("http://localhost:8080/realms/meurealm")
                                        .claim("preferred_username", "joao.silva")
                                        .claim("email", "joao.silva@exemplo.com"))))
                .andExpect(status().isOk())
                .andExpect(content().string("Endpoint protegido funcionando"));
    }

}
