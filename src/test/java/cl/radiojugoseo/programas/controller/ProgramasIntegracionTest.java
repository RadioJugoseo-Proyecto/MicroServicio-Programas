package cl.radiojugoseo.programas.controller;

import java.time.Instant;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;
import com.jayway.jsonpath.JsonPath;
import cl.radiojugoseo.programas.repository.ProgramaRepository;
import cl.radiojugoseo.programas.repository.TransmisionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:programas_integracion_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.sql.init.mode=never",
    "jugoseo.simulacion.intervalo-ms=3600000", "jugoseo.simulacion.factor-velocidad=1",
    "JWT_SECRET=" + ProgramasIntegracionTest.CLAVE
})
class ProgramasIntegracionTest {
    static final String CLAVE = "cmFkaW9qdWdvc2VvLWp3dC1zb2xvLXRlc3RpbmctMDAwMQ==";
    private static final String P = "/api/v1/programas", T = "/api/v1/transmisiones";
    private static final String PROGRAMA = """
        {"nombre":"Programa de prueba","descripcion":"Original","locutorId":6,
         "activo":true,"slug":"programa-prueba","conductor":"Locutor de prueba",
         "imagen":"radio.png","parrafos":["Texto original"],"caracteristicas":["Musica"],
         "horarios":[{"diaSemana":"MONDAY","horaInicio":"22:00","horaFin":"01:00"},
                     {"diaSemana":"WEDNESDAY","horaInicio":"18:00","horaFin":"20:00"}]}
        """;
    private static final String CONTENIDO = """
        {"descripcion":"Contenido nuevo","imagen":"nueva.png","parrafos":["Nuevo texto"],"caracteristicas":["Entrevistas"]}
        """;
    @Autowired WebApplicationContext contexto;
    @Autowired DataSource dataSource;
    @Autowired ProgramaRepository programas;
    @Autowired TransmisionRepository transmisiones;
    private MockMvc mvc;

    @BeforeEach void preparar() throws Exception {
        try (var c = dataSource.getConnection()) {
            assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:programas_integracion_test"));
        }
        transmisiones.deleteAll();
        programas.deleteAll();
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }
    private String token(long id, String rol, String tipo, String emisor, Instant vence, byte[] clave) {
        var encoder = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(clave,"HmacSHA256"))
                .algorithm(MacAlgorithm.HS256).build();
        var claims = JwtClaimsSet.builder().issuer(emisor).subject(Long.toString(id))
                .issuedAt(vence.minusSeconds(3600)).expiresAt(vence)
                .claim("rol",rol).claim("tipo",tipo).claim("versionCuenta",0L).build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
    }
    private byte[] clave() { return Base64.getDecoder().decode(CLAVE); }
    private String auth(long id,String rol) {
        return token(id,rol,"acceso","radiojugoseo-usuarios",Instant.now().plusSeconds(1800),clave());
    }
    private String admin() { return auth(5,"Administrador"); }
    private String locutor() { return auth(6,"Locutor"); }
    private String id(MvcResult r) throws Exception {
        return JsonPath.read(r.getResponse().getContentAsString(),"$.id").toString();
    }
    private String crear(String json) throws Exception {
        return id(mvc.perform(post(P).header("Authorization",admin()).contentType(APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn());
    }
    @Test void crudAdministradorYLecturaPublica() throws Exception {
        String id = crear(PROGRAMA);
        mvc.perform(get(P)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(P+"/ahora")).andExpect(status().isOk());
        mvc.perform(get(P+"/"+id)).andExpect(status().isOk()).andExpect(jsonPath("$.horarios.length()").value(2));
        mvc.perform(put(P+"/"+id).header("Authorization",admin()).contentType(APPLICATION_JSON)
                .content(PROGRAMA.replace("Original","Editado"))).andExpect(status().isOk()).andExpect(jsonPath("$.descripcion").value("Editado"));
        mvc.perform(delete(P+"/"+id).header("Authorization",admin())).andExpect(status().isNoContent());
        mvc.perform(get(P+"/"+id)).andExpect(status().isNotFound()).andExpect(jsonPath("$.mensaje").exists());
    }
    @Test void restringeCrudPorRol() throws Exception {
        String id = crear(PROGRAMA);
        mvc.perform(post(P).contentType(APPLICATION_JSON).content(PROGRAMA)).andExpect(status().isUnauthorized());
        for (String bearer : new String[]{locutor(),auth(9,"Cliente")}) {
            mvc.perform(post(P).header("Authorization",bearer).contentType(APPLICATION_JSON).content(PROGRAMA)).andExpect(status().isForbidden());
            mvc.perform(put(P+"/"+id).header("Authorization",bearer).contentType(APPLICATION_JSON).content(PROGRAMA)).andExpect(status().isForbidden());
            mvc.perform(delete(P+"/"+id).header("Authorization",bearer)).andExpect(status().isForbidden());
        }
    }
    @Test void contenidoEditorialSoloLocutorAsignadoOAdmin() throws Exception {
        String id = crear(PROGRAMA);
        for (String bearer : new String[]{auth(7,"Locutor"),auth(9,"Cliente")}) {
            mvc.perform(put(P+"/"+id+"/contenido").header("Authorization",bearer).contentType(APPLICATION_JSON).content(CONTENIDO)).andExpect(status().isForbidden());
        }
        mvc.perform(put(P+"/"+id+"/contenido").header("Authorization",locutor()).contentType(APPLICATION_JSON).content(CONTENIDO))
                .andExpect(status().isOk()).andExpect(jsonPath("$.descripcion").value("Contenido nuevo"))
                .andExpect(jsonPath("$.locutorId").value(6)).andExpect(jsonPath("$.horarios.length()").value(2))
                .andExpect(jsonPath("$.nombre").value("Programa de prueba"));
        mvc.perform(put(P+"/"+id+"/contenido").header("Authorization",admin()).contentType(APPLICATION_JSON)
                .content(CONTENIDO.replace("Contenido nuevo","Edicion admin"))).andExpect(status().isOk());
    }
    @Test void validaJsonHorarioYSlugDuplicado() throws Exception {
        crear(PROGRAMA);
        mvc.perform(post(P).header("Authorization",admin()).contentType(APPLICATION_JSON).content(PROGRAMA)).andExpect(status().isConflict());
        for (String body : new String[]{"{", "{}", PROGRAMA.replace("01:00","22:00")}) {
            mvc.perform(post(P).header("Authorization",admin()).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensaje").exists());
        }
    }
    @Test void cicloDeTransmisionYConservacionDelHistorial() throws Exception {
        String id = crear(PROGRAMA);
        String tx = id(mvc.perform(post(P+"/"+id+"/transmisiones").header("Authorization",locutor()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.estado").value("EN_VIVO")).andReturn());
        mvc.perform(get(T).param("estado","EN_VIVO")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(T+"/"+tx)).andExpect(status().isOk());
        mvc.perform(get(T)).andExpect(status().isOk());
        mvc.perform(post(P+"/"+id+"/transmisiones").header("Authorization",locutor())).andExpect(status().isConflict());
        mvc.perform(post(T+"/"+tx+"/finalizar").header("Authorization",auth(7,"Locutor"))).andExpect(status().isForbidden());
        mvc.perform(post(T+"/"+tx+"/finalizar").header("Authorization",locutor())).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("FINALIZADA"));
        mvc.perform(get(T).param("estado","EN_VIVO")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete(P+"/"+id).header("Authorization",admin())).andExpect(status().isConflict());
    }
    @Test void soloUnaEmisionActiva() throws Exception {
        String a = crear(PROGRAMA), b = crear(PROGRAMA.replace("programa-prueba","segundo-programa"));
        mvc.perform(post(P+"/"+a+"/transmisiones").header("Authorization",admin())).andExpect(status().isCreated());
        mvc.perform(post(P+"/"+b+"/transmisiones").header("Authorization",admin())).andExpect(status().isConflict());
    }
    @Test void rechazaTokensInvalidos() throws Exception {
        Instant futuro = Instant.now().plusSeconds(1800);
        byte[] otraClave = new byte[32];
        for (String bearer : new String[]{
                token(5,"Administrador","renovacion","radiojugoseo-usuarios",futuro,clave()),
                token(5,"Administrador","acceso","otro-emisor",futuro,clave()),
                token(5,"Administrador","acceso","radiojugoseo-usuarios",Instant.now().minusSeconds(600),clave()),
                token(5,"Administrador","acceso","radiojugoseo-usuarios",futuro,otraClave)}) {
            mvc.perform(post(P).header("Authorization",bearer).contentType(APPLICATION_JSON).content(PROGRAMA)).andExpect(status().isUnauthorized());
        }
        assertEquals(0,programas.count());
    }
    @Test void documentaOperacionesProtegidas() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
            .andExpect(jsonPath("$.paths['/api/v1/programas'].post.security[0].bearerAuth").exists());
    }
}
