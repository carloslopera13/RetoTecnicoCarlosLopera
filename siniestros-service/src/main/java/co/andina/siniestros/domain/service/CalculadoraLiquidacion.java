package co.andina.siniestros.domain.service;

import co.andina.siniestros.domain.model.Cobertura;
import co.andina.siniestros.domain.model.Liquidacion;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class CalculadoraLiquidacion {

    public static final long SMMLV = 1_750_905L;
    private static final long PORCENTAJE_UMBRAL_PERDIDA_TOTAL = 75L;
    private static final long CIEN = 100L;
    private static final BigDecimal TASA_DEDUCIBLE = new BigDecimal("0.10");

    private CalculadoraLiquidacion() {
    }

    public static Liquidacion calcular(long valorComercial, long valorReparacion) {
        if (valorComercial <= 0 || valorReparacion <= 0) {
            throw new IllegalArgumentException("El valor comercial y el de reparación deben ser positivos");
        }
        return esPerdidaTotal(valorComercial, valorReparacion)
                ? liquidar(Cobertura.PTD, valorComercial, diezPorCiento(valorComercial))
                : liquidar(Cobertura.PPD, valorReparacion, Math.max(diezPorCiento(valorReparacion), SMMLV));
    }

    private static boolean esPerdidaTotal(long valorComercial, long valorReparacion) {
        return Math.multiplyExact(valorReparacion, CIEN)
                >= Math.multiplyExact(valorComercial, PORCENTAJE_UMBRAL_PERDIDA_TOTAL);
    }

    private static long diezPorCiento(long valor) {
        return BigDecimal.valueOf(valor).multiply(TASA_DEDUCIBLE).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private static Liquidacion liquidar(Cobertura cobertura, long indemnizacion, long deducible) {
        return new Liquidacion(cobertura, deducible, Math.max(0L, indemnizacion - deducible));
    }
}
