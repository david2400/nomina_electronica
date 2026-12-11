package com.essenza.nomina_electronica.orquestacion.aplicacion;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import com.essenza.nomina_electronica.calculo.CalculadoraNomina;
import com.essenza.nomina_electronica.calculo.ErrorCalculoException;
import com.essenza.nomina_electronica.observacion.NuevaObservacion;
import com.essenza.nomina_electronica.observacion.Observaciones;
import com.essenza.nomina_electronica.observacion.TipoObservacion;
import com.essenza.nomina_electronica.registro.RegistroNomina;
import com.essenza.nomina_electronica.registro.Registros;
import com.essenza.nomina_electronica.registro.ResultadoGuardado;
import com.essenza.nomina_electronica.solicitud.AvanceSolicitud;
import com.essenza.nomina_electronica.solicitud.ProcesadorSolicitud;
import com.essenza.nomina_electronica.solicitud.SolicitudEnProceso;
import com.essenza.nomina_electronica.solicitud.TipoSolicitud;
import com.essenza.nomina_electronica.validacion.RevisionRegistros;

/**
 * Flujo de una solicitud de generación (las de ENVIO las lleva {@link OrquestadorEnvio}). Por cada empleado pendiente:
 * <ol>
 *   <li>Calcula su registro. Si falla por datos, anota la observación y sigue con el siguiente.</li>
 *   <li>Lo revisa con las reglas de validación. Cada falla queda en observaciones.</li>
 *   <li>Lo guarda: si no cambió no hace nada; si cambió y no se ha enviado guarda una versión nueva;
 *       si ya se envió no toca lo enviado, guarda la versión nueva como ajuste pendiente y anota la diferencia.</li>
 *   <li>Informa el avance.</li>
 * </ol>
 * En una masiva, primero define el universo y al final elimina los registros no enviados de
 * empleados que ya no están en el periodo.
 * <p>
 * Un error de base de datos detiene la solicitud (no es culpa del empleado); se retoma después
 * con los empleados que faltaban.
 */
@Component
class OrquestadorGeneracion implements ProcesadorSolicitud {

    private static final Logger log = LoggerFactory.getLogger(OrquestadorGeneracion.class);

    private final ObjectProvider<CalculadoraNomina> calculadora;
    private final RevisionRegistros revision;
    private final Registros registros;
    private final Observaciones observaciones;
    private final OrquestadorEnvio envio;

    OrquestadorGeneracion(ObjectProvider<CalculadoraNomina> calculadora, RevisionRegistros revision,
            Registros registros, Observaciones observaciones, OrquestadorEnvio envio) {
        this.calculadora = calculadora;
        this.revision = revision;
        this.registros = registros;
        this.observaciones = observaciones;
        this.envio = envio;
    }

    @Override
    public void procesar(SolicitudEnProceso solicitud, AvanceSolicitud avance) {
        if (solicitud.tipo() == TipoSolicitud.ENVIO) {
            envio.procesar(solicitud, avance);
            return;
        }
        if (solicitud.tipo() == TipoSolicitud.ELIMINACION) {
            envio.eliminar(solicitud, avance);
            return;
        }
        CalculadoraNomina calc = calculadora.getIfAvailable();
        if (calc == null) {
            throw new IllegalStateException("Todavía no hay cálculo configurado en el servicio.");
        }

        List<String> universo = solicitud.empleados();
        List<String> pendientes = solicitud.empleadosPendientes();
        if (!solicitud.empleadosDefinidos()) {
            avance.cambiarEtapa(solicitud.id(), "Buscando empleados del periodo");
            universo = List.copyOf(calc.empleadosDelPeriodo(solicitud.anio(), solicitud.mes()));
            avance.definirEmpleados(solicitud.id(), universo);
            pendientes = universo;
        }

        int total = universo.size();
        int hechos = total - pendientes.size();
        for (String empleado : pendientes) {
            hechos++;
            avance.cambiarEtapa(solicitud.id(), "Procesando " + hechos + " de " + total);
            Resultado r = procesarEmpleado(calc, solicitud, empleado);
            avance.empleadoTerminado(solicitud.id(), empleado, r.conErrores(), r.mensaje());
        }

        if (solicitud.tipo() == TipoSolicitud.MASIVA) {
            avance.cambiarEtapa(solicitud.id(), "Eliminando registros que ya no aplican");
            Collection<String> eliminados = registros.eliminarNoEnviadosFuera(solicitud.anio(), solicitud.mes(), universo);
            if (!eliminados.isEmpty()) {
                log.info("Solicitud {}: {} registros no enviados ya no aplican y se eliminaron", solicitud.id(),
                        eliminados.size());
            }
            for (String empleado : registros.publicadosFuera(solicitud.anio(), solicitud.mes(), universo)) {
                observaciones.registrar(new NuevaObservacion(solicitud.id(), solicitud.anio(), solicitud.mes(), empleado,
                        "guardado", TipoObservacion.DIFERENCIA_EN_ENVIADO,
                        "El empleado ya no tiene nómina en el periodo, pero su documento se envió a la DIAN. "
                                + "Si corresponde, pida una solicitud ELIMINACION con este empleado."));
            }
        }
    }

    private Resultado procesarEmpleado(CalculadoraNomina calc, SolicitudEnProceso s, String empleado) {
        RegistroNomina registro;
        try {
            registro = calc.calcular(s.anio(), s.mes(), empleado);
        } catch (ErrorCalculoException e) {
            return anotar(s, empleado, "calculo", TipoObservacion.CALCULO, e.getMessage());
        } catch (DataAccessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("Error inesperado calculando el empleado {} en la solicitud {}", empleado, s.id(), e);
            return anotar(s, empleado, "calculo", TipoObservacion.ERROR_INESPERADO, String.valueOf(e));
        }

        List<String> errores = revision.revisar(registro);
        for (String error : errores) {
            observaciones.registrar(new NuevaObservacion(s.id(), s.anio(), s.mes(), empleado, "validacion",
                    TipoObservacion.VALIDACION, error));
        }

        ResultadoGuardado guardado = registros.guardar(registro, s.id(), !errores.isEmpty());
        if (guardado.accion() == ResultadoGuardado.Accion.AJUSTE_PENDIENTE) {
            String detalle = guardado.diferencias().entrySet().stream()
                    .map(Map.Entry::toString).collect(Collectors.joining(" | "));
            return anotar(s, empleado, "guardado", TipoObservacion.DIFERENCIA_EN_ENVIADO,
                    "El registro ya se envió y cambió. Quedó la versión " + guardado.version()
                            + " para enviarla como nota de ajuste en el próximo ENVIO. Cambios: " + detalle);
        }
        if (guardado.accion() == ResultadoGuardado.Accion.ELIMINADO) {
            return anotar(s, empleado, "guardado", TipoObservacion.DIFERENCIA_EN_ENVIADO,
                    "El empleado tiene nómina en el periodo, pero su documento se eliminó con nota de eliminación; "
                            + "el cálculo no se guardó.");
        }
        if (!errores.isEmpty()) {
            return new Resultado(true, String.join(" ", errores));
        }
        return new Resultado(false, null);
    }

    private Resultado anotar(SolicitudEnProceso s, String empleado, String etapa, TipoObservacion tipo, String mensaje) {
        observaciones.registrar(new NuevaObservacion(s.id(), s.anio(), s.mes(), empleado, etapa, tipo, mensaje));
        return new Resultado(true, mensaje);
    }

    private record Resultado(boolean conErrores, String mensaje) {
    }
}
