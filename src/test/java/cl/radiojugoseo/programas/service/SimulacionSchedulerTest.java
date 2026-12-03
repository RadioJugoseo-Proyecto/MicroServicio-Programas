package cl.radiojugoseo.programas.service;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
class SimulacionSchedulerTest {
    @Test void delegaAvanceAlServicio() {
        TransmisionService servicio = mock(TransmisionService.class);
        new SimulacionScheduler(servicio).tick();
        verify(servicio).avanzarSimulacion();
    }
}
