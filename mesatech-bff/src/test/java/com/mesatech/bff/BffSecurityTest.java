package com.mesatech.bff;

import com.mesatech.bff.service.DownstreamProxyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BffSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DownstreamProxyService proxyService;

    @Test
    void rechazaSinToken() throws Exception {
        mockMvc.perform(get("/v1/solicitudes"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void clienteNoPuedeVerTodasLasSolicitudesNiCrearCategoria() throws Exception {
        mockMvc.perform(get("/v1/solicitudes")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/v1/catalogo/categorias")
                        .contentType("application/json")
                        .content("{\"nombre\":\"Redes\"}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void clientePuedeVerSusPropiasSolicitudesV1YV2() throws Exception {
        when(proxyService.forwardToSolicitudes(eq(HttpMethod.GET), eq("/api/v1/solicitudes/mias"), isNull(), anyString()))
                .thenReturn(ResponseEntity.ok("[]"));
        when(proxyService.forwardToSolicitudes(eq(HttpMethod.GET), eq("/api/v2/solicitudes/mias"), isNull(), anyString()))
                .thenReturn(ResponseEntity.ok("{\"apiVersion\":\"v2\",\"total\":0,\"solicitudes\":[]}"));

        mockMvc.perform(get("/v1/solicitudes/mias")
                        .with(jwt().jwt(j -> j.claim("oid", "user-123"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/v2/solicitudes/mias")
                        .with(jwt().jwt(j -> j.claim("oid", "user-123"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"))))
                .andExpect(status().isOk());
    }

    @Test
    void administradorPuedeCrearCategoria() throws Exception {
        when(proxyService.forwardToCatalogo(eq(HttpMethod.POST), eq("/api/v1/catalogo/categorias"), anyString()))
                .thenReturn(ResponseEntity.status(201).body("{\"eventoPublicado\":true}"));

        mockMvc.perform(post("/v1/catalogo/categorias")
                        .contentType("application/json")
                        .content("{\"nombre\":\"Cloud\"}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))))
                .andExpect(status().isCreated());
    }
}
