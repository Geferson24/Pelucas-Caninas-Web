package com.veterinaria.pelucascaninas.service;

import com.veterinaria.pelucascaninas.entity.PedidoEntity;
import com.veterinaria.pelucascaninas.repository.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InventarioPedidoService {
    private final ProductoRepository productos;
    private final DetallePedidoRepository detalles;

    /** El llamador debe tener bloqueado el pedido para serializar confirmación y cancelación. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void cambiarEstado(PedidoEntity pedido, String nuevo) {
        String anterior = pedido.getEstado();
        if (anterior.equals(nuevo)) return;
        if (List.of("ENTREGADO", "CANCELADO").contains(anterior))
            throw error("Un pedido entregado o cancelado no se puede reabrir.");
        if ("ENTREGADO".equals(nuevo) && !"CONFIRMADO".equals(anterior))
            throw error("Confirma el pedido antes de marcarlo como entregado.");
        if ("PENDIENTE".equals(nuevo)) throw error("Un pedido confirmado no puede volver a pendiente; cancélalo si corresponde.");
        if ("CONFIRMADO".equals(nuevo) || ("CANCELADO".equals(nuevo) && pedido.isStockDescontado())) {
            var lineas = pedido.getId() == null ? List.<com.veterinaria.pelucascaninas.entity.DetallePedidoEntity>of()
                    : detalles.findByPedidoIdOrderByIdDesc(pedido.getId());
            if ("CONFIRMADO".equals(nuevo) && lineas.isEmpty()) throw error("Agrega productos antes de confirmar el pedido.");
            var ordenadas = lineas.stream().sorted(Comparator.comparing(d -> d.getProducto().getId())).toList();
            for (var linea : ordenadas) {
                var producto = productos.bloquearPorId(linea.getProducto().getId()).orElseThrow(() -> error("El producto ya no existe."));
                int cambiados = "CONFIRMADO".equals(nuevo)
                        ? productos.descontarStock(producto.getId(),linea.getCantidad())
                        : productos.devolverStock(producto.getId(),linea.getCantidad(),Integer.MAX_VALUE-linea.getCantidad());
                if(cambiados!=1) throw error("No hay stock disponible para " + producto.getNombre() + ". Revisa el inventario.");
            }
            pedido.setStockDescontado("CONFIRMADO".equals(nuevo));
        }
        pedido.setEstado(nuevo);
    }
    private FormularioInvalidoException error(String mensaje) { return new FormularioInvalidoException("estado", mensaje); }
}
