package com.essenza.nomina_electronica.parametrizacion.dominio;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.essenza.nomina_electronica.parametrizacion.Destino;

/**
 * Cambio de la regla de un concepto a partir de un periodo. destino null quita la regla: desde ese
 * periodo el concepto cae en "otros conceptos" u "otras deducciones".
 */
public record CambioConcepto(int concepto, Destino destino, String subtipo, BigDecimal porcentaje, int desde,
        String motivo, String autor) {

    public static CambioConcepto crear(Integer concepto, Destino destino, String subtipo, BigDecimal porcentaje,
            Integer anioDesde, Integer mesDesde, String motivo, String autor) {
        List<String> errores = new ArrayList<>();
        if (concepto == null || concepto <= 0) {
            errores.add("El concepto es obligatorio y es el Id de dbo.Concepto de NOMINA2.");
        }
        String sub = subtipo == null || subtipo.isBlank() ? null : subtipo.trim();
        if (destino == null) {
            if (sub != null || porcentaje != null) {
                errores.add("Para quitar la regla no se envía subtipo ni porcentaje.");
            }
        } else {
            if (destino.subtipos().isEmpty() && sub != null) {
                errores.add(destino + " no lleva subtipo.");
            }
            if (!destino.subtipos().isEmpty() && (sub == null || !destino.subtipos().contains(sub))) {
                errores.add(destino + " necesita un subtipo entre " + destino.subtipos() + ".");
            }
            if (destino.llevaPorcentaje() && (porcentaje == null || porcentaje.signum() < 0)) {
                errores.add(destino + " necesita un porcentaje mayor o igual a 0.");
            }
            if (!destino.llevaPorcentaje() && porcentaje != null) {
                errores.add(destino + " no lleva porcentaje.");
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
        String porque = texto(motivo, "motivo", 500, errores);
        String quien = texto(autor, "autor", 100, errores);
        if (!errores.isEmpty()) {
            throw new CambioInvalidoException(String.join(" ", errores));
        }
        return new CambioConcepto(concepto, destino, sub, porcentaje, desde, porque, quien);
    }

    static String texto(String valor, String campo, int largo, List<String> errores) {
        String t = valor == null ? "" : valor.trim();
        if (t.isEmpty() || t.length() > largo) {
            errores.add("El " + campo + " es obligatorio y tiene máximo " + largo + " caracteres.");
        }
        return t;
    }
}
