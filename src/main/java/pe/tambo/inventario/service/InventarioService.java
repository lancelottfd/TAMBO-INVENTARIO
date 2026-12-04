package pe.tambo.inventario.service;

import com.google.common.base.Strings;
import org.apache.commons.lang3.StringUtils;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.tambo.inventario.dao.*;
import pe.tambo.inventario.model.*;
import java.util.List;

@Service
public class InventarioService {
    private static final Logger log = LoggerFactory.getLogger(InventarioService.class);
    private static final Logger audit = LoggerFactory.getLogger("AUDITORIA");
    private final ProductoRepository productos;
    private final CategoriaRepository categorias;
    private final ProveedorRepository proveedores;
    private final MovimientoRepository movimientos;
    private final MeterRegistry metricas;

    public InventarioService(ProductoRepository productos, CategoriaRepository categorias,
            ProveedorRepository proveedores, MovimientoRepository movimientos, MeterRegistry metricas) {
        this.productos = productos; this.categorias = categorias;
        this.proveedores = proveedores; this.movimientos = movimientos;
        this.metricas = metricas;
        // Métricas de negocio expuestas en /actuator/prometheus
        Gauge.builder("tambo.productos.stock_bajo", productos, ProductoRepository::contarStockBajo)
                .description("Productos con stock <= stock mínimo").register(metricas);
        Gauge.builder("tambo.productos.agotados", productos, r -> r.countByStock(0))
                .description("Productos con stock 0").register(metricas);
        Gauge.builder("tambo.productos.total", productos, ProductoRepository::count)
                .description("Productos registrados").register(metricas);
    }

    public List<Producto> listarProductos(String busqueda) {
        if (Strings.isNullOrEmpty(busqueda) || StringUtils.isBlank(busqueda)) return productos.findAll();
        String termino = busqueda.trim();
        return productos.findByNombreContainingIgnoreCaseOrCodigoContainingIgnoreCase(termino, termino);
    }
    public List<Categoria> listarCategorias() { return categorias.findAll(); }
    public List<Proveedor> listarProveedores() { return proveedores.findAll(); }
    public List<Movimiento> ultimosMovimientos() { return movimientos.findTop20ByOrderByFechaDesc(); }
    public List<Producto> productosConStockBajo() { return productos.findAll().stream().filter(p -> p.getStock() <= p.getStockMinimo()).toList(); }
    public long contarProductos() { return productos.count(); }
    public long contarAgotados() { return productos.countByStock(0); }
    public Producto buscarProducto(Long id) {
        return productos.findById(id).orElseThrow(() -> new IllegalArgumentException("Producto no encontrado."));
    }
    public Categoria buscarCategoria(Long id) {
        return categorias.findById(id).orElseThrow(() -> new IllegalArgumentException("Categoría no encontrada."));
    }

    @Transactional
    public Producto guardarProducto(Producto producto, Long categoriaId) {
        // La categoría se asigna antes de validar/guardar el producto.
        producto.setCategoria(buscarCategoria(categoriaId));

        if (StringUtils.isBlank(producto.getCodigo()) || StringUtils.isBlank(producto.getNombre())) {
            throw new IllegalArgumentException("Código y nombre son obligatorios.");
        }
        if (producto.getPrecio() == null || producto.getPrecio().signum() < 0) {
            throw new IllegalArgumentException("El precio debe ser mayor o igual a cero.");
        }
        if (producto.getStock() < 0 || producto.getStockMinimo() < 0) {
            throw new IllegalArgumentException("El stock y el stock mínimo no pueden ser negativos.");
        }
        if (productos.findByCodigoIgnoreCase(producto.getCodigo().trim()).isPresent()) {
            throw new IllegalArgumentException("Ya existe un producto con ese código.");
        }

        producto.setCodigo(producto.getCodigo().trim());
        producto.setNombre(producto.getNombre().trim());
        Producto guardado = productos.save(producto);
        audit.info("PRODUCTO_CREADO codigo={} nombre={}", guardado.getCodigo(), guardado.getNombre());
        return guardado;
    }
    @Transactional
    public void eliminarProducto(Long id) {
        Producto producto = buscarProducto(id);
        producto.setActivo(false);
        productos.save(producto);
        audit.info("PRODUCTO_DESACTIVADO id={} codigo={}", id, producto.getCodigo());
    }
    @Transactional
    public void cancelarMovimiento(Long movimientoId, String usuario) {
        Movimiento movimiento = movimientos.findById(movimientoId)
                .orElseThrow(() -> new IllegalArgumentException("Movimiento no encontrado."));
        if (movimiento.isCancelado()) {
            log.warn("Intento de cancelar movimiento {} ya cancelado (usuario {})", movimientoId, usuario);
            throw new IllegalArgumentException("El movimiento ya fue cancelado.");
        }

        Producto producto = movimiento.getProducto();
        if ("ENTRADA".equals(movimiento.getTipo())) {
            if (producto.getStock() < movimiento.getCantidad()) {
                log.warn("Cancelación rechazada del movimiento {}: stock insuficiente para revertir", movimientoId);
                throw new IllegalArgumentException("No se puede cancelar la entrada porque el stock actual es insuficiente para revertirla.");
            }
            producto.setStock(producto.getStock() - movimiento.getCantidad());
        } else {
            producto.setStock(producto.getStock() + movimiento.getCantidad());
        }
        productos.save(producto);
        movimiento.cancelar(StringUtils.defaultIfBlank(usuario, "sistema"));
        movimientos.save(movimiento);
        metricas.counter("tambo.movimientos.cancelados", "tipo", String.valueOf(movimiento.getTipo())).increment();
        audit.info("MOVIMIENTO_CANCELADO id={} por={}", movimientoId, StringUtils.defaultIfBlank(usuario, "sistema"));
    }

    @Transactional
    public Movimiento registrarMovimiento(Long productoId, String tipo, int cantidad, String motivo, String ubicacion, String usuario) {
        if (cantidad <= 0) {
            metricas.counter("tambo.movimientos.rechazados", "motivo", "cantidad_invalida").increment();
            log.warn("Movimiento rechazado: cantidad inválida ({}) producto id {} usuario {}", cantidad, productoId, usuario);
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        }
        Producto producto = buscarProducto(productoId);
        String tipoNormalizado = StringUtils.upperCase(StringUtils.trimToEmpty(tipo));
        if (!tipoNormalizado.equals("ENTRADA") && !tipoNormalizado.equals("SALIDA"))
            throw new IllegalArgumentException("El tipo debe ser ENTRADA o SALIDA.");
        if (tipoNormalizado.equals("SALIDA") && producto.getStock() < cantidad) {
            metricas.counter("tambo.movimientos.rechazados", "motivo", "stock_insuficiente").increment();
            log.warn("Salida rechazada: stock insuficiente producto id {} (disponible {}, pedido {}) usuario {}",
                    productoId, producto.getStock(), cantidad, usuario);
            throw new IllegalArgumentException("Stock insuficiente. Disponible: " + producto.getStock());
        }
        producto.setStock(tipoNormalizado.equals("ENTRADA") ? producto.getStock() + cantidad : producto.getStock() - cantidad);
        productos.save(producto);
        Movimiento movimiento = movimientos.save(new Movimiento(producto, tipoNormalizado, cantidad,
                StringUtils.defaultIfBlank(motivo, "Sin motivo especificado"),
                StringUtils.defaultIfBlank(ubicacion, "No especificada"),
                StringUtils.defaultIfBlank(usuario, "sistema")));
        metricas.counter("tambo.movimientos.registrados", "tipo", tipoNormalizado).increment();
        audit.info("MOVIMIENTO_REGISTRADO id={} tipo={} productoId={} cantidad={} stockResultante={}",
                movimiento.getId(), tipoNormalizado, productoId, cantidad, producto.getStock());
        if (producto.getStock() <= producto.getStockMinimo()) {
            log.warn("Stock bajo: producto id {} ({}) quedó en {} (mínimo {})",
                    productoId, producto.getCodigo(), producto.getStock(), producto.getStockMinimo());
        }
        return movimiento;
    }
}
