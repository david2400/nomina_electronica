package com.essenza.nomina_electronica.parametrizacion.api;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.essenza.nomina_electronica.parametrizacion.Destino;
import com.essenza.nomina_electronica.parametrizacion.ParametrizacionPeriodo;
import com.essenza.nomina_electronica.parametrizacion.Parametro;
import com.essenza.nomina_electronica.parametrizacion.aplicacion.ServicioParametrizacion;
import com.essenza.nomina_electronica.parametrizacion.dominio.CambioConcepto;
import com.essenza.nomina_electronica.parametrizacion.dominio.CambioInvalidoException;
import com.essenza.nomina_electronica.parametrizacion.dominio.CambioParametro;
import com.essenza.nomina_electronica.parametrizacion.infraestructura.ParametrizacionRepositorio.Fila;

/**
 * Parametrización del cálculo (la llama PHP con X-Api-Key):
 * <ul>
 *   <li>GET /api/parametrizacion?anio=2026&amp;mes=5: reglas de conceptos y parámetros vigentes en el periodo.</li>
 *   <li>GET /api/parametrizacion/catalogo: secciones con sus subtipos, y parámetros con su descripción.</li>
 *   <li>POST /api/parametrizacion/conceptos: cambia la regla de un concepto desde un periodo.</li>
 *   <li>POST /api/parametrizacion/parametros: cambia el valor de un parámetro desde un periodo.</li>
 *   <li>GET /api/parametrizacion/conceptos/{concepto}/historial y /parametros/{parametro}/historial.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/parametrizacion")
class ParametrizacionController {

    record CambioConceptoRequest(Integer concepto, Destino destino, String subtipo, BigDecimal porcentaje,
            Integer anioDesde, Integer mesDesde, String motivo, String autor) {
    }

    record CambioParametroRequest(Parametro parametro, String valor, Integer anioDesde, Integer mesDesde,
            String motivo, String autor) {
    }

    record SeccionCatalogo(Destino destino, boolean devengado, List<String> subtipos, boolean llevaPorcentaje) {
    }

    record Catalogo(List<SeccionCatalogo> secciones, Map<Parametro, String> parametros) {
    }

    private final ServicioParametrizacion servicio;

    ParametrizacionController(ServicioParametrizacion servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    ParametrizacionPeriodo vigente(@RequestParam int anio, @RequestParam int mes) {
        return servicio.vigente(anio, mes);
    }

    @GetMapping("/catalogo")
    Catalogo catalogo() {
        return new Catalogo(
                Arrays.stream(Destino.values())
                        .map(d -> new SeccionCatalogo(d, d.devengado(), d.subtipos(), d.llevaPorcentaje())).toList(),
                Arrays.stream(Parametro.values()).collect(java.util.stream.Collectors.toMap(p -> p, Parametro::descripcion,
                        (a, b) -> a, () -> new java.util.EnumMap<>(Parametro.class))));
    }

    @PostMapping("/conceptos")
    ResponseEntity<Void> cambiarConcepto(@RequestBody CambioConceptoRequest r) {
        servicio.cambiar(CambioConcepto.crear(r.concepto(), r.destino(), r.subtipo(), r.porcentaje(), r.anioDesde(),
                r.mesDesde(), r.motivo(), r.autor()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/parametros")
    ResponseEntity<Void> cambiarParametro(@RequestBody CambioParametroRequest r) {
        servicio.cambiar(CambioParametro.crear(r.parametro(), r.valor(), r.anioDesde(), r.mesDesde(), r.motivo(),
                r.autor()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/conceptos/{concepto}/historial")
    List<Fila> historialConcepto(@PathVariable int concepto) {
        return servicio.historialConcepto(concepto);
    }

    @GetMapping("/parametros/{parametro}/historial")
    List<Fila> historialParametro(@PathVariable Parametro parametro) {
        return servicio.historialParametro(parametro);
    }

    @ExceptionHandler
    ProblemDetail invalido(CambioInvalidoException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        p.setTitle("Cambio de parametrización inválido");
        return p;
    }
}
