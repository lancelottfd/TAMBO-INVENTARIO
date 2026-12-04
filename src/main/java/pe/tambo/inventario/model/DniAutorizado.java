package pe.tambo.inventario.model;
import jakarta.persistence.*;
@Entity @Table(name="dni_autorizados") public class DniAutorizado { @Id @Column(length=8) private String dni; @Column(nullable=false) private boolean utilizado=false; public DniAutorizado(){} public DniAutorizado(String dni){this.dni=dni;} public String getDni(){return dni;} public boolean isUtilizado(){return utilizado;} public void setUtilizado(boolean v){utilizado=v;} }
