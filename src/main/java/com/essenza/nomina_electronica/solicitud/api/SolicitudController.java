package com.essenza.nomina_electronica.solicitud.api;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.essenza.nomina_electronica.solicitud.aplicacion.ServicioSolicitudes;
import com.essenza.nomina_electronica.solicitud.dominio.NuevaSolicitud;
import com.essenza.nomina_electronica.solicitud.dominio.Solicitud;

/**
 * Lo que llama la aplicación PHP:
 * <ul>
 *   <li>POST /api/solicitudes: registra la solicitud y responde 202 de inmediato.</li>
 *   <li>GET /api/solicitudes/activa: la solicitud en curso, para mostrar el porcentaje (204 si no hay).</li>
 *   <li>GET /api/solicitudes/{id}: estado de una solicitud; el detalle por empleado solo al terminar.</li>
 *   <li>GET /api/solicitudes?limite=20: las últimas solicitudes.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/solicitudes")
class SolicitudController {

    private final ServicioSolicitudes servicio;

    SolicitudController(ServicioSolicitudes servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    ResponseEntity<SolicitudResponse> crear(@RequestBody CrearSolicitudRequest pedido) {
        NuevaSolicitud nueva = NuevaSolicitud.crear(pedido.anio(), pedido.mes(), pedido.tipo(),
                pedido.solicitante(), pedido.empleados());
        Solicitud creada = servicio.crear(nueva);
        return ResponseEntity.accepted()
                .location(URI.create("/api/solicitudes/" + creada.id()))
                .body(SolicitudResponse.de(creada, null));
    }

    @GetMapping("/activa")
    ResponseEntity<SolicitudResponse> activa() {
        return servicio.activa()
                .map(s -> ResponseEntity.ok(SolicitudResponse.de(s, null)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/{id}")
    SolicitudResponse consultar(@PathVariable long id) {
        Solicitud s = servicio.consultar(id);
        return SolicitudResponse.de(s, servicio.resultadoEmpleados(s).orElse(null));
    }

    @GetMapping
    List<SolicitudResponse> recientes(@RequestParam(defaultValue = "20") int limite) {
        return servicio.recientes(limite).stream().map(s -> SolicitudResponse.de(s, null)).toList();
    }
}
