package co.edu.unal.rutaun.normativa.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unal.rutaun.compartido.Momento;
import co.edu.unal.rutaun.compartido.ParteDelAnio;
import co.edu.unal.rutaun.compartido.PeriodoAcademico;
import co.edu.unal.rutaun.normativa.ClasificacionRegla;
import co.edu.unal.rutaun.normativa.dominio.Afectacion;
import co.edu.unal.rutaun.normativa.dominio.DatosDeRegla;
import co.edu.unal.rutaun.normativa.dominio.Fuente;
import co.edu.unal.rutaun.normativa.dominio.Norma;
import co.edu.unal.rutaun.normativa.dominio.Regla;
import co.edu.unal.rutaun.normativa.dominio.TipoAfectacion;
import co.edu.unal.rutaun.normativa.dominio.Vigencia;
import co.edu.unal.rutaun.normativa.persistencia.DatosDeReglaJson;
import co.edu.unal.rutaun.normativa.persistencia.NormaRepository;
import co.edu.unal.rutaun.normativa.persistencia.ReglaEntity;
import co.edu.unal.rutaun.normativa.persistencia.ReglaRepository;
import co.edu.unal.rutaun.soporte.PruebaDeIntegracion;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * TT-04-T3 (#91): ida y vuelta de {@link Regla} (dominio, entidad, base, entidad, dominio).
 *
 * <p>No lleva {@code @Transactional}: cada operación del repositorio hace commit de verdad, así la
 * lectura sale de la base y no de la memoria de Hibernate.
 */
@PruebaDeIntegracion
class ReglaMapperTest {

  @Autowired private NormaRepository normas;
  @Autowired private ReglaRepository reglas;

  private Norma norma;
  private final List<UUID> reglasGuardadas = new ArrayList<>();

  /** Guarda la norma de la que cuelgan las reglas (la tabla {@code regla} tiene su clave). */
  @BeforeEach
  void guardarLaNorma() {
    norma = ReglasDePrueba.normaNueva();
    normas.save(NormaMapper.aEntidad(norma));
  }

  /**
   * Borra lo que guardó la prueba, en orden inverso, porque aquí sí se hizo commit y una regla no
   * se puede borrar antes que la que la afecta.
   */
  @AfterEach
  void limpiar() {
    for (int i = reglasGuardadas.size() - 1; i >= 0; i--) {
      reglas.deleteById(reglasGuardadas.get(i));
    }
    normas.deleteById(norma.id().valor());
  }

  @Test
  void tt04_reglaDeCadaCategoriaIdaYVuelta() {
    List<DatosDeRegla> todos = ReglasDePrueba.datosDeTodasLasCategorias();

    for (DatosDeRegla datos : todos) {
      Regla original = ReglasDePrueba.regla(norma, datos);

      Regla reconstruida = guardarYLeer(original);

      // Regla.equals solo compara el id; la comparación recursiva revisa todos los campos.
      assertThat(reconstruida)
          .as("regla de datos %s", datos.getClass().getSimpleName())
          .usingRecursiveComparison()
          .isEqualTo(original);
    }
  }

  @Test
  void tt04_reglaConVigenciaPropiaYAfectacionIdaYVuelta() {
    Regla afectada = ReglasDePrueba.regla(norma, new DatosDeRegla.DeOtraCategoria());
    guardarYLeer(afectada);
    Regla conVigenciaHasta =
        Regla.registrar(
            "Carga temporal",
            "Rige durante el 2026",
            new Fuente(norma.id(), "art. 2 (transitorio)"),
            Optional.of(
                new Vigencia(
                    new Momento.EnFecha(LocalDate.of(2026, 1, 1)),
                    Optional.of(new Momento.EnFecha(LocalDate.of(2026, 12, 31))))),
            ClasificacionRegla.INFORMATIVA,
            Optional.of(
                new Afectacion(
                    TipoAfectacion.EXCEPTUA,
                    Optional.of(afectada.id()),
                    Optional.empty(),
                    Optional.empty())),
            new DatosDeRegla.DeOtraCategoria());
    Regla conVigenciaAbierta =
        Regla.registrar(
            "Carga permanente",
            "Rige desde el 2027",
            new Fuente(norma.id(), "art. 3"),
            Optional.of(
                new Vigencia(new Momento.EnFecha(LocalDate.of(2027, 1, 1)), Optional.empty())),
            ClasificacionRegla.DEL_PLAN,
            Optional.empty(),
            new DatosDeRegla.DeRequisitoDeGrado());

    assertThat(guardarYLeer(conVigenciaHasta))
        .usingRecursiveComparison()
        .isEqualTo(conVigenciaHasta);
    assertThat(guardarYLeer(conVigenciaAbierta))
        .usingRecursiveComparison()
        .isEqualTo(conVigenciaAbierta);
  }

  @Test
  void tt04_unaReglaConVigenciaPorPeriodoSeGuardaYSeLeeIgual() {
    Regla porPeriodo =
        conVigencia(
            new Vigencia(
                new Momento.EnPeriodo(new PeriodoAcademico(2026, ParteDelAnio.PRIMERO)),
                Optional.of(new Momento.EnFecha(LocalDate.of(2026, 7, 31)))));

    assertThat(guardarYLeer(porPeriodo)).usingRecursiveComparison().isEqualTo(porPeriodo);
  }

  @Test
  void uc07_paso5_unaAfectacionAUnArticuloSeGuardaYSeLeeIgual() {
    Regla conArticulo =
        conAfectacion(
            new Afectacion(
                TipoAfectacion.MODIFICA,
                Optional.empty(),
                Optional.of(new Fuente(norma.id(), "art. 7")),
                Optional.empty()));

    assertThat(guardarYLeer(conArticulo)).usingRecursiveComparison().isEqualTo(conArticulo);
  }

  @Test
  void uc07_paso5_unaAfectacionConInicioSeGuardaYSeLeeIgual() {
    Regla afectada = ReglasDePrueba.regla(norma, new DatosDeRegla.DeOtraCategoria());
    guardarYLeer(afectada);
    Regla conFecha =
        conAfectacion(
            new Afectacion(
                TipoAfectacion.DEROGA,
                Optional.of(afectada.id()),
                Optional.empty(),
                Optional.of(new Momento.EnFecha(LocalDate.of(2027, 1, 1)))));
    Regla conPeriodo =
        conAfectacion(
            new Afectacion(
                TipoAfectacion.DEROGA,
                Optional.of(afectada.id()),
                Optional.empty(),
                Optional.of(
                    new Momento.EnPeriodo(new PeriodoAcademico(2027, ParteDelAnio.PRIMERO)))));

    assertThat(guardarYLeer(conFecha)).usingRecursiveComparison().isEqualTo(conFecha);
    assertThat(guardarYLeer(conPeriodo)).usingRecursiveComparison().isEqualTo(conPeriodo);
  }

  @Test
  void tt04_reglaConCategoriaDesconocidaNoSeReconstituye() {
    ReglaEntity invalida =
        entidadAMano("DECRETO", new DatosDeReglaJson.OtraJson(DatosDeReglaJson.ESQUEMA));

    assertThatThrownBy(() -> ReglaMapper.aDominio(invalida))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("DECRETO");
  }

  @Test
  void tt04_reglaConDatosIncompletosNoSeReconstituye() {
    // «PROGRAMA» exige creditosExigidos; el JSON no lo trae.
    ReglaEntity invalida =
        entidadAMano("PROGRAMA", new DatosDeReglaJson.ProgramaJson(DatosDeReglaJson.ESQUEMA, null));

    assertThatThrownBy(() -> ReglaMapper.aDominio(invalida))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("PROGRAMA");
  }

  /** Guarda la regla, la lee de la base y la reconstruye. */
  private Regla guardarYLeer(Regla regla) {
    reglasGuardadas.add(regla.id().valor());
    reglas.save(ReglaMapper.aEntidad(regla));
    ReglaEntity leida = reglas.findById(regla.id().valor()).orElseThrow();
    return ReglaMapper.aDominio(leida);
  }

  private Regla conVigencia(Vigencia vigencia) {
    return Regla.registrar(
        "Objeto",
        "Enunciado",
        new Fuente(norma.id(), "art. 1"),
        Optional.of(vigencia),
        ClasificacionRegla.INFORMATIVA,
        Optional.empty(),
        new DatosDeRegla.DeOtraCategoria());
  }

  private Regla conAfectacion(Afectacion afectacion) {
    return Regla.registrar(
        "Objeto",
        "Enunciado",
        new Fuente(norma.id(), "art. 1"),
        Optional.empty(),
        ClasificacionRegla.DEL_PLAN,
        Optional.of(afectacion),
        new DatosDeRegla.DeOtraCategoria());
  }

  private ReglaEntity entidadAMano(String categoria, DatosDeReglaJson datos) {
    return new ReglaEntity(
        UUID.randomUUID(),
        norma.id().valor(),
        categoria,
        "Objeto",
        "Enunciado",
        "art. 1",
        null,
        null,
        "DEL_PLAN",
        null,
        null,
        null,
        null,
        null,
        datos);
  }
}
