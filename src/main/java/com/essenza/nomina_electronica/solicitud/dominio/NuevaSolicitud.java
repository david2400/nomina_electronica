package com.essenza.nomina_electronica.solicitud.dominio;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.essenza.nomina_electronica.solicitud.TipoSolicitud;

/**
 * Solicitud validada, lista para guardarse. Las reglas:
 * <ul>
 *   <li>año entre 2020 y 2100 y mes entre 1 y 12;</li>
 *   <li>INDIVIDUAL lleva entre 1 y {@value #MAXIMO_EMPLEADOS} empleados; MASIVA no lleva lista;
 *       ENVIO puede llevarla o no (sin lista envía todo lo listo del periodo); ELIMINACION la necesita;</li>
 *   <li>cada código de empleado tiene entre 1 y 20 caracteres; los repetidos se cuentan una vez.</li>
 * </ul>
 */
public record NuevaSolicitud(int anio, int mes, TipoSolicitud tipo, String solicitante, List<String> empleados) {

    public static final int MAXIMO_EMPLEADOS = 2000;
    private static final int LARGO_MAXIMO_EMPLEADO = 20;
    private static final int LARGO_MAXIMO_SOLICITANTE = 100;

    public NuevaSolicitud {
        empleados = List.copyOf(empleados);
    }

    public static NuevaSolicitud crear(Integer anio, Integer mes, TipoSolicitud tipo, String solicitante,
            List<String> empleados) {
        List<String> errores = new ArrayList<>();
        if (anio == null || anio < 2020 || anio > 2100) {
            errores.add("El año debe estar entre 2020 y 2100.");
        }
        if (mes == null || mes < 1 || mes > 12) {
            errores.add("El mes debe estar entre 1 y 12.");
        }
        if (tipo == null) {
            errores.add("El tipo es obligatorio (INDIVIDUAL, MASIVA, ENVIO o ELIMINACION).");
        }
        String quien = solicitante == null ? "" : solicitante.trim();
        if (quien.isEmpty() || quien.length() > LARGO_MAXIMO_SOLICITANTE) {
            errores.add("El solicitante es obligatorio y tiene máximo " + LARGO_MAXIMO_SOLICITANTE + " caracteres.");
        }

        Set<String> unicos = new LinkedHashSet<>();
        if (empleados != null) {
            for (String e : empleados) {
                String codigo = e == null ? "" : e.trim();
                if (codigo.isEmpty() || codigo.length() > LARGO_MAXIMO_EMPLEADO) {
                    errores.add("Cada empleado debe tener entre 1 y " + LARGO_MAXIMO_EMPLEADO + " caracteres.");
                    break;
                }
                unicos.add(codigo);
            }
        }
        if (tipo == TipoSolicitud.INDIVIDUAL && unicos.isEmpty()) {
            errores.add("Una solicitud INDIVIDUAL necesita al menos un empleado.");
        }
        if (tipo == TipoSolicitud.ELIMINACION && unicos.isEmpty()) {
            errores.add("Una solicitud ELIMINACION necesita la lista de empleados cuyo documento se elimina.");
        }
        if (tipo == TipoSolicitud.MASIVA && !unicos.isEmpty()) {
            errores.add("Una solicitud MASIVA no lleva lista de empleados: procesa todo el periodo.");
        }
        if (unicos.size() > MAXIMO_EMPLEADOS) {
            errores.add("Máximo " + MAXIMO_EMPLEADOS + " empleados por solicitud.");
        }

        if (!errores.isEmpty()) {
            throw new SolicitudInvalidaException(errores);
        }
        return new NuevaSolicitud(anio, mes, tipo, quien, new ArrayList<>(unicos));
    }
}
