package co.andina.siniestros.domain.model;

import co.andina.siniestros.domain.exception.RangoConsultaInvalidoException;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record ConsultaSiniestros(String polizaNumero, LocalDate desde, LocalDate hasta, int pagina, int tamano) {

    public static final int VENTANA_DEFECTO_DIAS = 90;
    public static final int RANGO_MAXIMO_DIAS = 366;
    public static final int PAGINA_DEFECTO = 0;
    public static final int TAMANO_DEFECTO = 100;
    public static final int TAMANO_MAXIMO = 500;

    public ConsultaSiniestros {
        if (desde.isAfter(hasta)) {
            throw new RangoConsultaInvalidoException("La fecha desde no puede ser posterior a la fecha hasta");
        }
        if (ChronoUnit.DAYS.between(desde, hasta) > RANGO_MAXIMO_DIAS) {
            throw new RangoConsultaInvalidoException("El rango de fechas no puede superar " + RANGO_MAXIMO_DIAS + " días");
        }
        if (pagina < 0) {
            throw new RangoConsultaInvalidoException("La página no puede ser negativa");
        }
        if (tamano < 1 || tamano > TAMANO_MAXIMO) {
            throw new RangoConsultaInvalidoException("El tamaño de página debe estar entre 1 y " + TAMANO_MAXIMO);
        }
    }

    public static ConsultaSiniestros resolver(String polizaNumero, LocalDate desde, LocalDate hasta,
                                              Integer pagina, Integer tamano, LocalDate hoy) {
        LocalDate hastaEfectivo = hasta != null ? hasta : hoy;
        LocalDate desdeEfectivo = desde != null ? desde : hastaEfectivo.minusDays(VENTANA_DEFECTO_DIAS);
        return new ConsultaSiniestros(polizaNumero, desdeEfectivo, hastaEfectivo,
                pagina != null ? pagina : PAGINA_DEFECTO,
                tamano != null ? tamano : TAMANO_DEFECTO);
    }

    public int limiteConExceso() {
        return tamano + 1;
    }

    public long desplazamiento() {
        return (long) pagina * tamano;
    }
}
