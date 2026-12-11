package com.essenza.nomina_electronica.parametrizacion.dominio;

import java.util.ArrayList;
import java.util.List;

import com.essenza.nomina_electronica.parametrizacion.Parametro;

/** Nuevo valor de un parámetro a partir de un periodo. */
public record CambioParametro(Parametro parametro, String valor, int desde, String motivo, String autor) {

    public static CambioParametro crear(Parametro parametro, String valor, Integer anioDesde, Integer mesDesde,
            String motivo, String autor) {
        List<String> errores = new ArrayList<>();
        if (parametro == null) {
            errores.add("El parámetro es obligatorio.");
        }
        String v = CambioConcepto.texto(valor, "valor", 200, errores);
        if (parametro != null && parametro.name().startsWith("PORCENTAJE") && !v.isEmpty()) {
            try {
                if (new java.math.BigDecimal(v).signum() < 0) {
                    errores.add("El porcentaje no puede ser negativo.");
                }
            } catch (NumberFormatException e) {
                errores.add("El valor de " + parametro + " debe ser un número.");
            }
        }
        int desde = 0;
        if (anioDesde == null || mesDesde == null) {
            errores.add("El periodo desde (anioDesde y mesDesde) es obligatorio.");
        } else {
            try {
                desde = Periodo.de(anioDesde, mesDesde);
                if (desde < Periodo.PRIMERO) {
                    errores.add("La parametrización empieza en " + Periodo.texto(Periodo.PRIMERO) + ".");
                }
            } catch (CambioInvalidoException e) {
                errores.add(e.getMessage());
            }
        }
        String porque = CambioConcepto.texto(motivo, "motivo", 500, errores);
        String quien = CambioConcepto.texto(autor, "autor", 100, errores);
        if (!errores.isEmpty()) {
            throw new CambioInvalidoException(String.join(" ", errores));
        }
        return new CambioParametro(parametro, v, desde, porque, quien);
    }
}
