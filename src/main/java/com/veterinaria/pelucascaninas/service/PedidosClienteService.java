package com.veterinaria.pelucascaninas.service;

import com.veterinaria.pelucascaninas.entity.*;
import com.veterinaria.pelucascaninas.repository.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class PedidosClienteService {
    private final PedidoRepository pedidos;
    private final DetallePedidoRepository detalles;
    private final ProductoRepository productos;
    private final ClienteRepository clientes;
    public record Linea(Integer id, String nombre, int cantidad, BigDecimal precio) implements java.io.Serializable {
        public BigDecimal importe() { return precio.multiply(BigDecimal.valueOf(cantidad)); }
    }
    public record Borrador(Integer usuarioId, String token, List<Linea> lineas, LocalDateTime fecha) implements java.io.Serializable {
        public BigDecimal total() { return lineas.stream().map(Linea::importe).reduce(BigDecimal.ZERO,BigDecimal::add); }
        public String carrito() { return lineas.stream().map(l -> l.id()+":"+l.cantidad()).collect(java.util.stream.Collectors.joining(",")); }
    }
    public Borrador preparar(Integer usuarioId, String carrito) {
        if (carrito == null || carrito.isBlank() || carrito.length()>1500) throw error("Tu carrito está vacío o no es válido. Vuelve al catálogo.");
        String[] partes=carrito.split(",",-1);
        if(partes.length>30) throw error("El pedido admite hasta 30 productos distintos.");
        var lineas=new TreeMap<Integer,Linea>();
        try {
            for(String parte:partes) {
                if(!parte.matches("[0-9]{1,9}:[0-9]{1,2}")) throw error("Revisa los productos y cantidades de tu carrito.");
                var par=parte.split(":"); int id=Integer.parseInt(par[0]), cantidad=Integer.parseInt(par[1]);
                if(id<=0 || cantidad<1 || cantidad>99 || lineas.containsKey(id)) throw error("Revisa los productos y cantidades de tu carrito.");
                var p=productos.findById(id).orElseThrow(() -> error("Un producto ya no está disponible. Actualiza el carrito."));
                disponible(p,cantidad);
                lineas.put(id,new Linea(id,p.getNombre(),cantidad,p.getPrecio()));
            }
        } catch(NumberFormatException ex) { throw error("El carrito no es válido."); }
        var borrador=new Borrador(usuarioId,UUID.randomUUID().toString(),List.copyOf(lineas.values()),LocalDateTime.now());
        if(borrador.total().compareTo(new BigDecimal("9999999999.99"))>0) throw error("El total supera el máximo permitido. Reduce las cantidades.");
        return borrador;
    }
    @Transactional
    public Integer enviar(Integer usuarioId, Borrador borrador, String observaciones) {
        if(borrador==null || !usuarioId.equals(borrador.usuarioId()) || borrador.fecha().isBefore(LocalDateTime.now().minusMinutes(15)))
            throw error("El resumen venció. Actualiza el carrito antes de enviar el pedido.");
        var cliente=clientes.findByUsuarioId(usuarioId).orElseThrow(() -> error("Completa tu perfil antes de enviar un pedido."));
        var seleccionados=new LinkedHashMap<Linea,ProductoEntity>();
        for(var linea:borrador.lineas()) {
            var p=productos.bloquearPorId(linea.id()).orElseThrow(() -> error("Un producto ya no está disponible."));
            disponible(p,linea.cantidad());
            if(p.getPrecio().compareTo(linea.precio())!=0) throw error("Cambió el precio de un producto. Actualiza el resumen antes de enviar.");
            seleccionados.put(linea,p);
        }
        var pedido=new PedidoEntity(); pedido.setCliente(cliente); pedido.setEstado("PENDIENTE"); pedido.setCanal("WEB");
        pedido.setObservaciones(observaciones==null || observaciones.isBlank()?null:observaciones.trim());
        pedido.setTotal(borrador.total()); pedidos.saveAndFlush(pedido);
        seleccionados.forEach((linea,producto) -> {
            var d=new DetallePedidoEntity(); d.setPedido(pedido); d.setProducto(producto);
            d.setCantidad(linea.cantidad()); d.setPrecioUnitario(linea.precio()); detalles.save(d);
        });
        detalles.flush();
        return pedido.getId();
    }
    public List<PedidoEntity> listar(Integer usuarioId) { return pedidos.findByClienteUsuarioIdOrderByIdDesc(usuarioId); }
    public PedidoEntity propio(Integer usuarioId,Integer id) { return pedidos.findByIdAndClienteUsuarioId(id,usuarioId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)); }
    public List<DetallePedidoEntity> detalle(Integer usuarioId,Integer id) { propio(usuarioId,id);return detalles.findByPedidoIdOrderByIdDesc(id); }
    private void disponible(ProductoEntity p,int cantidad) {
        if(!"ACTIVO".equals(p.getEstado()) || p.getPrecio()==null || p.getStock()<cantidad)
            throw error("No hay existencias suficientes de "+p.getNombre()+". Revisa tu carrito o contáctanos.");
    }
    private FormularioInvalidoException error(String mensaje) { return new FormularioInvalidoException("",mensaje); }
}
