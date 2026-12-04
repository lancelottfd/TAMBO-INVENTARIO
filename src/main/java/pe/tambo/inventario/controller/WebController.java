package pe.tambo.inventario.controller;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import pe.tambo.inventario.model.Producto;
import pe.tambo.inventario.model.Movimiento;
import pe.tambo.inventario.service.InventarioService;
import java.security.Principal;

@Controller
public class WebController {
    private final pe.tambo.inventario.service.RegistroUsuarioService registroUsuarioService;
    private final InventarioService service;
    private final pe.tambo.inventario.service.MovimientoPdfService movimientoPdfService;
    public WebController(InventarioService service, pe.tambo.inventario.service.MovimientoPdfService movimientoPdfService, pe.tambo.inventario.service.RegistroUsuarioService registroUsuarioService) {
        this.service = service; this.movimientoPdfService = movimientoPdfService; this.registroUsuarioService = registroUsuarioService;
    }

    @GetMapping("/login") public String login() { return "login"; }

    @GetMapping("/usuarios")
    public String administrarUsuarios(Model model, Principal principal) {
        model.addAttribute("usuarios", registroUsuarioService.listarUsuarios());
        model.addAttribute("usuarioActual", principal.getName());
        return "usuarios";
    }

    @PostMapping("/usuarios/{id}/rol")
    public String cambiarRol(@PathVariable Long id, @RequestParam String rol) {
        try { registroUsuarioService.cambiarRol(id, rol); return "redirect:/usuarios?actualizado"; }
        catch (IllegalArgumentException ex) { return "redirect:/usuarios?error"; }
    }



    @GetMapping("/registro") public String registro(){return "registro";}
    @PostMapping("/registro") public String registrarCuenta(@RequestParam String dni,@RequestParam String nombre,@RequestParam String username,@RequestParam String password,@RequestParam String confirmPassword,Model model){
        if(!password.equals(confirmPassword)){model.addAttribute("error","Las contraseñas no coinciden.");return "registro";}
        try{registroUsuarioService.registrar(dni,nombre,username,password);return "redirect:/login?registrado";}catch(IllegalArgumentException ex){model.addAttribute("error",ex.getMessage());model.addAttribute("dni",dni);model.addAttribute("nombre",nombre);model.addAttribute("username",username);return "registro";}
    }

    @GetMapping("/")
    public String dashboard(Model model, Principal principal) {
        model.addAttribute("totalProductos", service.contarProductos());
        model.addAttribute("agotados", service.contarAgotados());
        model.addAttribute("stockBajo", service.productosConStockBajo().size());
        model.addAttribute("totalBajos", service.productosConStockBajo().size());
        model.addAttribute("movimientos", service.ultimosMovimientos());
        model.addAttribute("usuarioActual", principal.getName());
        return "index";
    }

    @GetMapping("/productos")
    public String productos(@RequestParam(defaultValue = "") String q, Model model, Principal principal) {
        model.addAttribute("productos", service.listarProductos(q));
        model.addAttribute("categorias", service.listarCategorias());
        model.addAttribute("q", q);
        model.addAttribute("usuarioActual", principal.getName());
        model.addAttribute("totalBajos", service.productosConStockBajo().size());
        return "productos";
    }

    @PostMapping("/productos")
    public String crearProducto(@ModelAttribute Producto producto,
                                @RequestParam Long categoriaId, Model model) {
        try { service.guardarProducto(producto, categoriaId); }
        catch (IllegalArgumentException ex) {
            model.addAttribute("productos", service.listarProductos(""));
            model.addAttribute("categorias", service.listarCategorias());
            model.addAttribute("q", "");
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("usuarioActual", "admin");
            model.addAttribute("totalBajos", service.productosConStockBajo().size());
            return "productos";
        }
        return "redirect:/productos?guardado";
    }

    @PostMapping("/productos/{id}/desactivar")
    public String desactivarProducto(@PathVariable Long id) {
        service.eliminarProducto(id);
        return "redirect:/productos";
    }

    @GetMapping("/movimientos")
    public String movimientos(Model model, Principal principal) {
        model.addAttribute("movimientos", service.ultimosMovimientos());
        model.addAttribute("productos", service.listarProductos(""));
        model.addAttribute("usuarioActual", principal.getName());
        model.addAttribute("totalBajos", service.productosConStockBajo().size());
        return "movimientos";
    }

    @PostMapping("/movimientos")
    public String registrarMovimiento(@RequestParam Long productoId, @RequestParam String tipo,
            @RequestParam int cantidad, @RequestParam(required = false) String motivo,
            @RequestParam(required = false) String ubicacion, Principal principal, Model model) {
        try {
            Movimiento movimiento = service.registrarMovimiento(productoId, tipo, cantidad, motivo, ubicacion, principal.getName());
            return "redirect:/movimientos/" + movimiento.getId() + "/pdf";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("movimientos", service.ultimosMovimientos());
            model.addAttribute("productos", service.listarProductos(""));
            model.addAttribute("usuarioActual", principal.getName());
            model.addAttribute("totalBajos", service.productosConStockBajo().size());
            return "movimientos";
        }
    }


    @PostMapping("/movimientos/{id}/cancelar")
    public String cancelarMovimiento(@PathVariable Long id, Principal principal, Model model) {
        try {
            service.cancelarMovimiento(id, principal.getName());
            return "redirect:/movimientos?cancelado";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("movimientos", service.ultimosMovimientos());
            model.addAttribute("productos", service.listarProductos(""));
            model.addAttribute("usuarioActual", principal.getName());
            model.addAttribute("totalBajos", service.productosConStockBajo().size());
            return "movimientos";
        }
    }

    @GetMapping("/movimientos/{id}/pdf")
    public org.springframework.http.ResponseEntity<byte[]> descargarMovimientoPdf(@PathVariable Long id) {
        byte[] pdf = movimientoPdfService.generarPdf(id);
        return org.springframework.http.ResponseEntity.ok()
                .header("Content-Type", "application/pdf")
                .header("Content-Disposition", "inline; filename=movimiento-" + id + ".pdf")
                .body(pdf);
    }
    @GetMapping("/alertas")
    public String alertas(Model model, Principal principal) {
        java.util.List<Producto> alertas = service.productosConStockBajo();
        model.addAttribute("productos", alertas);
        model.addAttribute("totalBajos", alertas.size());
        model.addAttribute("totalAgotados", alertas.stream().filter(p -> p.getStock() == 0).count());
        model.addAttribute("totalPorReponer", alertas.stream().filter(p -> p.getStock() > 0).count());
        model.addAttribute("usuarioActual", principal.getName());
        return "alertas";
    }
}
