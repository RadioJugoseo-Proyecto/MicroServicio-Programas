package cl.radiojugoseo.programas.dto;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class HorariosValidacionTest {
    private static final DayOfWeek LUNES = DayOfWeek.MONDAY;
    private static final LocalTime INICIO = LocalTime.of(22,0), FIN = LocalTime.of(1,0);
    private ProgramaRequest solicitud(DayOfWeek dia, LocalTime inicio, LocalTime fin, List<HorarioRequest> horarios) {
        return new ProgramaRequest("Programa",null,null,dia,inicio,fin,true,null,null,null,null,null,null,horarios);
    }
    @Test void admiteHorarioNocturnoYRechazaHorasIguales() {
        assertTrue(new HorarioRequest(LUNES,INICIO,FIN).isHorarioValido());
        assertFalse(new HorarioRequest(LUNES,INICIO,INICIO).isHorarioValido());
        assertTrue(new HorarioRequest(LUNES,null,FIN).isHorarioValido());
        assertTrue(new HorarioRequest(LUNES,INICIO,null).isHorarioValido());
    }
    @Test void verificaTodosLosHorariosRecibidos() {
        assertTrue(solicitud(null,null,null,List.of(new HorarioRequest(LUNES,INICIO,FIN))).isHorarioValido());
        for (HorarioRequest h : Arrays.asList(null,new HorarioRequest(null,INICIO,FIN),new HorarioRequest(LUNES,null,FIN),new HorarioRequest(LUNES,INICIO,null),new HorarioRequest(LUNES,INICIO,INICIO))) {
            assertFalse(solicitud(null,null,null,Arrays.asList(h)).isHorarioValido());
        }
    }
    @Test void verificaCompatibilidadConHorarioPrincipal() {
        assertTrue(solicitud(LUNES,INICIO,FIN,List.of()).isHorarioValido());
        assertFalse(solicitud(null,INICIO,FIN,null).isHorarioValido());
        assertFalse(solicitud(LUNES,null,FIN,null).isHorarioValido());
        assertFalse(solicitud(LUNES,INICIO,null,null).isHorarioValido());
        assertFalse(solicitud(LUNES,INICIO,INICIO,null).isHorarioValido());
    }
}
