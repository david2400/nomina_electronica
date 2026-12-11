package com.essenza.nomina_electronica.orquestacion.aplicacion;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.essenza.nomina_electronica.envio.RespuestasDian;
import com.essenza.nomina_electronica.envio.RespuestasDian.Respuesta;
import com.essenza.nomina_electronica.observacion.NuevaObservacion;
import com.essenza.nomina_electronica.observacion.Observaciones;
import com.essenza.nomina_electronica.observacion.TipoObservacion;
import com.essenza.nomina_electronica.registro.Registros;
import com.essenza.nomina_electronica.registro.Registros.Enviado;

/**
 * Revisa la respuesta de la DIAN de los registros ENVIADO del periodo (nel_respuestaenvio, solo lectura):
 * con 200 pasan a ACEPTADO; con otro código pasan a RECHAZADO y la respuesta completa queda en una
 * observación. Los que no tienen respuesta siguen ENVIADO.
 */
@Service
public class ServicioRespuestasDian {

    static final String ETAPA = "respuesta_dian";
    private static final int LARGO_MENSAJE = 4000;
    private static final Logger log = LoggerFactory.getLogger(ServicioRespuestasDian.class);

    /**
     * enviados: cuántos estaban ENVIADO; aceptados y rechazados: los que cambiaron, en orden de código.
     * eliminados y eliminacionesRechazadas: respuestas a notas de eliminación (rechazada vuelve a ACEPTADO).
     */
    public record Actualizacion(int anio, int mes, int enviados, List<String> aceptados, List<String> rechazados,
            List<String> eliminados, List<String> eliminacionesRechazadas) {
    }

    private final Registros registros;
    private final RespuestasDian respuestas;
    private final Observaciones observaciones;

    ServicioRespuestasDian(Registros registros, RespuestasDian respuestas, Observaciones observaciones) {
        this.registros = registros;
        this.respuestas = respuestas;
        this.observaciones = observaciones;
    }

    public Actualizacion actualizar(int anio, int mes) {
        return actualizar(anio, mes, null);
    }

    /** @param solicitudId solicitud de ENVIO que lo pide, para asociarle las observaciones (puede ser null) */
    Actualizacion actualizar(int anio, int mes, Long solicitudId) {
        if (anio < 2000 || anio > 2100 || mes < 1 || mes > 12) {
            throw new IllegalArgumentException("Periodo inválido: " + anio + "-" + mes);
        }
        List<Enviado> enviados = registros.enviadosDelPeriodo(anio, mes);
        List<String> aceptados = new ArrayList<>();
        List<String> rechazados = new ArrayList<>();
        for (Enviado e : enviados) {
            Optional<Respuesta> respuesta = respuestas.respuesta(anio, mes, e.empleado());
            if (respuesta.isEmpty()) {
                continue;
            }
            Respuesta r = respuesta.get();
            if (r.aceptada()) {
                if (registros.marcarAceptado(e.id())) {
                    aceptados.add(e.empleado());
                }
            } else if (registros.marcarRechazado(e.id())) {
                rechazados.add(e.empleado());
                observaciones.registrar(new NuevaObservacion(solicitudId, anio, mes, e.empleado(), ETAPA,
                        TipoObservacion.ENVIO, mensaje(r)));
            }
        }
        List<String> eliminados = new ArrayList<>();
        List<String> eliminacionesRechazadas = new ArrayList<>();
        for (Enviado e : registros.eliminacionesDelPeriodo(anio, mes)) {
            Optional<Respuesta> respuesta = respuestas.respuestaEliminacion(anio, mes, e.empleado());
            if (respuesta.isEmpty()) {
                continue;
            }
            Respuesta r = respuesta.get();
            if (!registros.marcarEliminacion(e.id(), r.aceptada())) {
                continue;
            }
            if (r.aceptada()) {
                eliminados.add(e.empleado());
            } else {
                eliminacionesRechazadas.add(e.empleado());
                observaciones.registrar(new NuevaObservacion(solicitudId, anio, mes, e.empleado(), ETAPA,
                        TipoObservacion.ENVIO, recortar("La DIAN no aceptó la nota de eliminación " + r.codigo()
                                + "; el documento sigue aceptado. Respuesta: " + campos(r))));
            }
        }
        if (!aceptados.isEmpty() || !rechazados.isEmpty() || !eliminados.isEmpty() || !eliminacionesRechazadas.isEmpty()) {
            log.info("{}-{}: de {} registros enviados, {} aceptados y {} rechazados por la DIAN", anio, mes,
                    enviados.size(), aceptados.size(), rechazados.size());
        }
        return new Actualizacion(anio, mes, enviados.size(), aceptados, rechazados, eliminados, eliminacionesRechazadas);
    }

    private static String mensaje(Respuesta r) {
        return recortar("La DIAN no aceptó el documento " + r.codigo() + ". Al corregirlo y volver a generar, el "
                + "siguiente ENVIO lo reemplaza. Respuesta: " + campos(r));
    }

    private static String campos(Respuesta r) {
        return r.campos().entrySet().stream().map(Map.Entry::toString).collect(Collectors.joining(" | "));
    }

    private static String recortar(String texto) {
        return texto.length() <= LARGO_MENSAJE ? texto : texto.substring(0, LARGO_MENSAJE - 3) + "...";
    }
}
