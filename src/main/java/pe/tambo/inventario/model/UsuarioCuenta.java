package pe.tambo.inventario.model;
import jakarta.persistence.*;
@Entity @Table(name="usuarios_cuenta", uniqueConstraints={@UniqueConstraint(columnNames="dni"),@UniqueConstraint(columnNames="username")})
public class UsuarioCuenta {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=8,unique=true) private String dni;
 @Column(nullable=false,unique=true) private String username;
 @Column(nullable=false) private String password;
 @Column(nullable=false) private String nombre;
 @Column(nullable=false,length=20) private String rol="CLIENTE";
 public UsuarioCuenta(){}
 public UsuarioCuenta(String dni,String username,String password,String nombre){this.dni=dni;this.username=username;this.password=password;this.nombre=nombre;this.rol="CLIENTE";}
 public Long getId(){return id;} public String getDni(){return dni;} public String getUsername(){return username;} public String getPassword(){return password;} public String getNombre(){return nombre;} public String getRol(){return rol;} public void setRol(String rol){this.rol=rol;}
}
