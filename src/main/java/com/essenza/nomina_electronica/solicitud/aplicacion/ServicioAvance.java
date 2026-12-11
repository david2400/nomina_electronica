package com.essenza.nomina_electronica.solicitud.aplicacion;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.essenza.nomina_electronica.solicitud.AvanceSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.EstadoEmpleado;
import com.essenza.nomina_electronica.solicitud.infraestructura.SolicitudRepositorio;

/** Registra el avance que informa el procesador y cierra la solicitud. */
@Service
class ServicioAvance implements AvanceSolicitud {

    static final String SIN_PROCESAR = "El proceso terminó sin procesar este empleado.";

    private final SolicitudRepositorio repositorio;
    private final Clock reloj;

    ServicioAvance(SolicitudRepositorio repositorio, Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    @Override
    @Transactional
    public void definirEmpleados(long solicitudId, Collection<String> empleados) {
        Set<String> unicos = new LinkedHashSet<>();
        for (String e : empleados) {
            String codigo = Objects.requireNonNull(e, "empleado").trim();
            if (codigo.isEmpty() || codigo.length() > 20) {
                throw new IllegalArgumentException("Código de empleado inválido: '" + e + "'");
            }
            unicos.add(codigo);
        }
        if (!repositorio.definirTotal(solicitudId, unicos.size(), ahora())) {
            throw new IllegalStateException("La solicitud " + solicitudId
                    + " no es una masiva en proceso sin empleados; no se pueden definir sus empleados.");
        }
        repositorio.insertarEmpleados(solicitudId, unicos);
    }

    @Override
    public void cambiarEtapa(long solicitudId, String etapa) {
        repositorio.cambiarEtapa(solicitudId, etapa, ahora());
    }

    @Override
    @Transactional
    public void empleadoTerminado(long solicitudId, String empleado, boolean conErrores, String mensaje) {
        LocalDateTime ahora = ahora();
        EstadoEmpleado estado = conErrores ? EstadoEmpleado.CON_ERRORES : EstadoEmpleado.PROCESADO;
        if (repositorio.terminarEmpleado(solicitudId, empleado, estado, mensaje, ahora)) {
            repositorio.sumarAvance(solicitudId, 1, conErrores ? 1 : 0, ahora);
        } else if (repositorio.existeEmpleado(solicitudId, empleado)) {
            repositorio.tocarAvance(solicitudId, ahora); // ya estaba terminado: no se cuenta dos veces
        } else {
            throw new IllegalArgumentException(
                    "El empleado " + empleado + " no pertenece a la solicitud " + solicitudId + ".");
        }
    }

    /** Cierra la solicitud. Los empleados que quedaron pendientes se cuentan como error. */
    @Transactional
    void terminar(long solicitudId) {
        LocalDateTime ahora = ahora();
        int sinProcesar = repositorio.cerrarEmpleadosPendientes(solicitudId, SIN_PROCESAR, ahora);
        if (sinProcesar > 0) {
            repositorio.sumarAvance(solicitudId, sinProcesar, sinProcesar, ahora);
        }
        repositorio.terminar(solicitudId, ahora);
    }

    void fallar(long solicitudId, String mensaje) {
        repositorio.fallar(solicitudId, mensaje, ahora());
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(reloj);
    }
}
