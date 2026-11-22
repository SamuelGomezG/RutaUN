package co.edu.unal.rutaun.normativa.persistencia;

import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

/**
 * Fila de la tabla {@code norma}: una norma con su vigencia y su alcance.
 *
 * <p>Guardar no sobrescribe: si el id ya existe, la inserción falla; para cambiar la fila, se lee y
 * se modifica la entidad leída.
 */
@Entity
@Table(name = "norma")
public class NormaEntity implements Persistable<UUID> {

  @Id private UUID id;

  /** Si la fila todavía no está en la base. JPA no lo guarda. */
  @Transient private boolean nueva = true;

  @Column(nullable = false)
  private String tipo;

  @Column(nullable = false)
  private String numero;

  @Column(nullable = false)
  private int anio;

  @Column(name = "organo_nombre", nullable = false)
  private String organoNombre;

  @Column(name = "organo_nivel", nullable = false)
  private String organoNivel;

  @Column(name = "organo_facultad_codigo")
  private String organoFacultadCodigo;

  @Column(name = "organo_clave", nullable = false)
  private String organoClave;

  @Column(name = "tipo_de_efecto", nullable = false)
  private String tipoDeEfecto;

  @Column(name = "fecha_expedicion", nullable = false)
  private LocalDate fechaExpedicion;

  @Column(name = "aplica_desde_tipo", nullable = false)
  private String aplicaDesdeTipo;

  @Column(name = "aplica_desde_fecha")
  private LocalDate aplicaDesdeFecha;

  @Column(name = "aplica_desde_periodo")
  private String aplicaDesdePeriodo;

  @Column(name = "vigente_hasta_tipo")
  private String vigenteHastaTipo;

  @Column(name = "vigente_hasta_fecha")
  private LocalDate vigenteHastaFecha;

  @Column(name = "vigente_hasta_periodo")
  private String vigenteHastaPeriodo;

  @Column(name = "enlace_regimen_legal")
  private String enlaceRegimenLegal;

  @Column(name = "tipo_alcance", nullable = false)
  private String tipoAlcance;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "alcance_detalle", nullable = false)
  private AlcanceJson alcanceDetalle;

  /**
   * Las reglas de la norma. La columna {@code norma_id} la administra esta colección, y la regla no
   * la mapea como campo propio (#143).
   */
  @OneToMany(cascade = CascadeType.PERSIST, orphanRemoval = false)
  @JoinColumn(name = "norma_id", nullable = false, updatable = false)
  private List<ReglaEntity> reglas = new ArrayList<>();

  /** Constructor sin argumentos que exige JPA. */
  protected NormaEntity() {}

  /** Crea una norma con sus reglas. */
  public NormaEntity(
      UUID id,
      String tipo,
      String numero,
      int anio,
      String organoNombre,
      String organoNivel,
      String organoFacultadCodigo,
      String organoClave,
      String tipoDeEfecto,
      LocalDate fechaExpedicion,
      ColumnasDeMomento aplicaDesde,
      ColumnasDeMomento vigenteHasta,
      String enlaceRegimenLegal,
      String tipoAlcance,
      AlcanceJson alcanceDetalle,
      List<ReglaEntity> reglas) {
    this.id = id;
    this.tipo = tipo;
    this.numero = numero;
    this.anio = anio;
    this.organoNombre = organoNombre;
    this.organoNivel = organoNivel;
    this.organoFacultadCodigo = organoFacultadCodigo;
    this.organoClave = organoClave;
    this.tipoDeEfecto = tipoDeEfecto;
    this.fechaExpedicion = fechaExpedicion;
    this.aplicaDesdeTipo = aplicaDesde.tipo();
    this.aplicaDesdeFecha = aplicaDesde.fecha();
    this.aplicaDesdePeriodo = aplicaDesde.periodo();
    this.vigenteHastaTipo = vigenteHasta == null ? null : vigenteHasta.tipo();
    this.vigenteHastaFecha = vigenteHasta == null ? null : vigenteHasta.fecha();
    this.vigenteHastaPeriodo = vigenteHasta == null ? null : vigenteHasta.periodo();
    this.enlaceRegimenLegal = enlaceRegimenLegal;
    this.tipoAlcance = tipoAlcance;
    this.alcanceDetalle = alcanceDetalle;
    this.reglas = new ArrayList<>(ArgumentChecks.copiaSinNulos(reglas, "reglas"));
  }

  @Override
  public UUID getId() {
    return id;
  }

  /** Spring Data hace {@code persist}, y no {@code merge}, mientras la entidad sea nueva. */
  @Override
  public boolean isNew() {
    return nueva;
  }

  /** Marca la entidad como ya guardada; la llaman JPA al insertar y al leer. */
  @PostPersist
  @PostLoad
  void marcarComoGuardada() {
    nueva = false;
  }

  public String getTipo() {
    return tipo;
  }

  public String getNumero() {
    return numero;
  }

  public int getAnio() {
    return anio;
  }

  public String getOrganoNombre() {
    return organoNombre;
  }

  public String getOrganoNivel() {
    return organoNivel;
  }

  public String getOrganoFacultadCodigo() {
    return organoFacultadCodigo;
  }

  public String getOrganoClave() {
    return organoClave;
  }

  public String getTipoDeEfecto() {
    return tipoDeEfecto;
  }

  public LocalDate getFechaExpedicion() {
    return fechaExpedicion;
  }

  public ColumnasDeMomento getAplicaDesde() {
    return new ColumnasDeMomento(aplicaDesdeTipo, aplicaDesdeFecha, aplicaDesdePeriodo);
  }

  public ColumnasDeMomento getVigenteHasta() {
    return vigenteHastaTipo == null
        ? null
        : new ColumnasDeMomento(vigenteHastaTipo, vigenteHastaFecha, vigenteHastaPeriodo);
  }

  public String getEnlaceRegimenLegal() {
    return enlaceRegimenLegal;
  }

  public String getTipoAlcance() {
    return tipoAlcance;
  }

  public AlcanceJson getAlcanceDetalle() {
    return alcanceDetalle;
  }

  /** Las reglas que contiene la norma. Devuelve una copia que no se puede modificar. */
  public List<ReglaEntity> getReglas() {
    return List.copyOf(reglas);
  }
}
