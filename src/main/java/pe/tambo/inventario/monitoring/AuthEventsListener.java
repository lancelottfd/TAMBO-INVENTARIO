package pe.tambo.inventario.monitoring;

import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

/** Registra en el log de auditoría y en métricas los inicios de sesión exitosos y fallidos. */
@Component
public class AuthEventsListener {
    private static final Logger audit = LoggerFactory.getLogger("AUDITORIA");
    private final MeterRegistry registry;

    public AuthEventsListener(MeterRegistry registry) { this.registry = registry; }

    @EventListener
    public void exito(AuthenticationSuccessEvent e) {
        audit.info("LOGIN_OK usuario={}", e.getAuthentication().getName());
        registry.counter("tambo.auth.intentos", "resultado", "exito").increment();
    }

    @EventListener
    public void fallo(AbstractAuthenticationFailureEvent e) {
        audit.warn("LOGIN_FALLIDO usuario={} motivo={}", e.getAuthentication().getName(),
                e.getException().getClass().getSimpleName());
        registry.counter("tambo.auth.intentos", "resultado", "fallo").increment();
    }
}
