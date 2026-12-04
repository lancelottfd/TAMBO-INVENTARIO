package pe.tambo.inventario.monitoring;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;
import pe.tambo.inventario.dao.ProductoRepository;

/**
 * Indicador de salud del negocio: expone cuántos productos están agotados.
 * Nunca pone el servicio en DOWN; solo informa (la alerta la define el plan de monitoreo).
 */
@Component("inventario")
public class StockHealthIndicator implements HealthIndicator {
    private final ProductoRepository productos;

    public StockHealthIndicator(ProductoRepository productos) { this.productos = productos; }

    @Override
    public Health health() {
        try {
            return Health.up()
                    .withDetail("productosRegistrados", productos.count())
                    .withDetail("productosAgotados", productos.countByStock(0))
                    .build();
        } catch (Exception ex) {
            return Health.down(ex).build();
        }
    }
}
