package cl.radiojugoseo.programas.config;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class JwtConfigTest {
    @Test void rechazaBase64Invalido() {
        assertThrows(IllegalStateException.class, () -> new JwtConfig().jwtDecoder("%%%"));
    }
    @Test void rechazaClaveCorta() {
        assertThrows(IllegalStateException.class, () -> new JwtConfig().jwtDecoder(Base64.getEncoder().encodeToString(new byte[16])));
    }
}
