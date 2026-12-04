package pe.tambo.inventario.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "movimientos")
public class Movimiento {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "producto_id")
    private Producto producto;
    @Column(nullable = false, length = 12) private String tipo;
    @Column(nullable = false) private int cantidad;
    @Column(length = 200) private String motivo;
    @Column(length = 150) private String ubicacion;
    @Column(nullable = false, length = 100) private String usuario;
    @Column(nullable = false, length = 20) private String estado = "ACTIVO";
    @Column(name = "cancelado_por", length = 100) private String canceladoPor;
    @Column(nullable = false) private LocalDateTime fecha = LocalDateTime.now();

    public Movimiento() {}
    public Movimiento(Producto producto, String tipo, int cantidad, String motivo, String ubicacion, String usuario) {
        this.producto = producto; this.tipo = tipo; this.cantidad = cantidad;
        this.motivo = motivo; this.ubicacion = ubicacion; this.usuario = usuario; this.fecha = LocalDateTime.now();
    }
    public Movimiento(Producto producto, String tipo, int cantidad, String motivo, String usuario) {
        this(producto, tipo, cantidad, motivo, "No especificada", usuario);
    }
    public Long getId() { return id; }
    public Producto getProducto() { return producto; }
    public String getTipo() { return tipo; }
    public int getCantidad() { return cantidad; }
    public String getMotivo() { return motivo; }
    public String getUbicacion() { return ubicacion == null || ubicacion.isBlank() ? "No especificada" : ubicacion; }
    public String getUsuario() { return usuario; }
    public String getEstado() { return estado; }
    public boolean isCancelado() { return "CANCELADO".equalsIgnoreCase(estado); }
    public void cancelar(String usuario) { this.estado = "CANCELADO"; this.canceladoPor = usuario; }
    public String getCanceladoPor() { return canceladoPor; }
    public LocalDateTime getFecha() { return fecha; }
}
