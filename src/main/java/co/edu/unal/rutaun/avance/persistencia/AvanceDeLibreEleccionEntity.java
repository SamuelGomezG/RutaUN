package co.edu.unal.rutaun.avance.persistencia;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * Fila de la tabla {@code avance_libre_eleccion}: los créditos de libre elección aprobados y en
 * curso que un estudiante registró para su programa (UC03-HU03, #15).
 *
 * <p>Guardar no sobrescribe a ciegas: mientras la entidad sea nueva, Spring Data hace {@code
 * persist}; una fila leída ya no es nueva, así que la actualización es un {@code merge}. La
 * restricción {@code UNIQUE (estudiante_id, programa_id)} garantiza un solo avance por par
 * estudiante/programa (I5, Requisito 7.1).
 *
 * <p>Privacidad (Requisito 7.2 / I5): {@code toString()} no expone los conteos de créditos ni el
 * estudiante, para no filtrar datos personales a los registros de diagnóstico.
 */
@Entity
@Table(name = "avance_libre_eleccion")
public class AvanceDeLibreEleccionEntity implements Persistable<UUID> {

  @Id private UUID id;

  /** Si la fila todavía no está en la base. JPA no lo guarda. */
  @Transient private boolean nueva = true;

  @Column(name = "estudiante_id", nullable = false)
  private UUID estudianteId;

  @Column(name = "programa_id", nullable = false)
  private UUID programaId;

  @Column(name = "creditos_aprobados", nullable = false)
  private int creditosAprobados;

  @Column(name = "creditos_en_curso")
  private Integer creditosEnCurso;

  @Column(name = "periodo_en_curso")
  private String periodoEnCurso;

  @Column(name = "version_consolidado")
  private Integer versionConsolidado;

  /** Constructor sin argumentos que exige JPA. */
  protected AvanceDeLibreEleccionEntity() {}

  /** Crea una fila de avance de libre elección. */
  public AvanceDeLibreEleccionEntity(
      UUID id,
      UUID estudianteId,
      UUID programaId,
      int creditosAprobados,
      Integer creditosEnCurso,
      String periodoEnCurso,
      Integer versionConsolidado) {
    this.id = id;
    this.estudianteId = estudianteId;
    this.programaId = programaId;
    this.creditosAprobados = creditosAprobados;
    this.creditosEnCurso = creditosEnCurso;
    this.periodoEnCurso = periodoEnCurso;
    this.versionConsolidado = versionConsolidado;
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

  public UUID getEstudianteId() {
    return estudianteId;
  }

  public UUID getProgramaId() {
    return programaId;
  }

  public int getCreditosAprobados() {
    return creditosAprobados;
  }

  public Integer getCreditosEnCurso() {
    return creditosEnCurso;
  }

  public String getPeriodoEnCurso() {
    return periodoEnCurso;
  }

  public Integer getVersionConsolidado() {
    return versionConsolidado;
  }

  /** Reemplaza los créditos aprobados declarados. */
  public void setCreditosAprobados(int creditosAprobados) {
    this.creditosAprobados = creditosAprobados;
  }

  /**
   * Reemplaza los créditos en curso y el periodo en que se registraron (ambos pueden ser nulos).
   */
  public void setCreditosEnCurso(Integer creditosEnCurso, String periodoEnCurso) {
    this.creditosEnCurso = creditosEnCurso;
    this.periodoEnCurso = periodoEnCurso;
  }

  /** Asocia o quita la versión del consolidado contra la que se registró el avance. */
  public void setVersionConsolidado(Integer versionConsolidado) {
    this.versionConsolidado = versionConsolidado;
  }

  /** No expone datos personales (Requisito 7.2 / I5): solo una etiqueta del tipo. */
  @Override
  public String toString() {
    return "AvanceDeLibreEleccionEntity";
  }
}
