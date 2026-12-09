package co.edu.unal.rutaun.soporte;

import co.edu.unal.rutaun.compartido.CodigoMateria;
import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.compartido.EstadoRegla;
import co.edu.unal.rutaun.compartido.Momento;
import co.edu.unal.rutaun.compartido.ParteDelAnio;
import co.edu.unal.rutaun.compartido.PeriodoAcademico;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.compartido.ReglaId;
import co.edu.unal.rutaun.normativa.BusquedaDeReglas;
import co.edu.unal.rutaun.normativa.ClasificacionRegla;
import co.edu.unal.rutaun.normativa.ConsolidadoVista;
import co.edu.unal.rutaun.normativa.ConsultaNormativaFacade;
import co.edu.unal.rutaun.normativa.EslabonVista;
import co.edu.unal.rutaun.normativa.ExpresionVista;
import co.edu.unal.rutaun.normativa.FuenteVista;
import co.edu.unal.rutaun.normativa.NormaVista;
import co.edu.unal.rutaun.normativa.ProgramaVista;
import co.edu.unal.rutaun.normativa.ReglaCompletaVista;
import co.edu.unal.rutaun.normativa.ReglaVista;
import co.edu.unal.rutaun.normativa.RestriccionVista;
import co.edu.unal.rutaun.normativa.RestriccionesDeMateriaVista;
import co.edu.unal.rutaun.normativa.TipoAlcance;
import co.edu.unal.rutaun.normativa.TipoDeCambio;
import co.edu.unal.rutaun.normativa.TipoDeRestriccion;
import co.edu.unal.rutaun.normativa.TipoNorma;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Fachada de consulta falsa, con datos fijos y sintéticos, para probar la vista sin persistencia.
 * Se crea con Ingeniería de Sistemas y Computación y tres reglas, o con ese programa y un
 * consolidado vigente sin reglas (UC06 ext. 4a). Además de esas tres, que rigen, la búsqueda conoce
 * una regla que ya no rige (UC06 ext. 5b), que el consolidado normal no muestra.
 */
public final class ConsultaNormativaFalsa implements ConsultaNormativaFacade {

  /** Identificador del programa de prueba. */
  public static final ProgramaId SISTEMAS =
      new ProgramaId(UUID.fromString("00000000-0000-0000-0000-000000000001"));

  /** Regla de carga de prueba: una sola norma y sin enlace a Régimen Legal. */
  public static final ReglaId ID_CARGA = new ReglaId(new UUID(0, 11));

  /** Regla de prerrequisito de prueba: una sola norma y con enlace a Régimen Legal. */
  public static final ReglaId ID_PRERREQUISITO = new ReglaId(new UUID(0, 12));

  /** Regla temporal de prueba: la expidió un acuerdo y la modifica otro, que es el que rige. */
  public static final ReglaId ID_TEMPORAL = new ReglaId(new UUID(0, 13));

  /** Regla de prueba que ya no rige: solo la devuelve la búsqueda con ese estado. */
  public static final ReglaId ID_YA_NO_RIGE = new ReglaId(new UUID(0, 14));

  /** Prerrequisito de prueba sin fuente registrada (UC05 ext. 4d). */
  public static final ReglaId ID_PRERREQUISITO_SIN_FUENTE = new ReglaId(new UUID(0, 15));

  /** Correquisito de prueba. */
  public static final ReglaId ID_CORREQUISITO = new ReglaId(new UUID(0, 16));

  /** Materia de prueba que no exige nada (UC05 ext. 3a). */
  public static final CodigoMateria MATERIA_SIN_RESTRICCIONES = new CodigoMateria("2000001");

  /** Materia de prueba con dos prerrequisitos, uno de ellos sin fuente, y un correquisito. */
  public static final CodigoMateria MATERIA_CON_RESTRICCIONES = new CodigoMateria("2000002");

  /** Materia de la fachada falsa cuya única restricción es una regla de habilitación. */
  public static final CodigoMateria MATERIA_CON_HABILITACION = new CodigoMateria("2000005");

  /** Materia de la fachada falsa que no se puede cursar desde el programa (UC05 ext. 4k). */
  public static final CodigoMateria MATERIA_NO_CURSABLE = new CodigoMateria("2000006");

  /** Materia de la fachada falsa con una restricción programada, una en revisión y una temporal. */
  public static final CodigoMateria MATERIA_CON_ESTADOS = new CodigoMateria("2000007");

  /** Regla de habilitación de {@link #MATERIA_CON_HABILITACION}. */
  public static final ReglaId ID_HABILITACION = new ReglaId(new UUID(0, 17));

  /** Enlace de prueba a Régimen Legal. */
  public static final String ENLACE = "https://regimen-legal.example.org/prueba-regla-12";

  private static final ProgramaVista PROGRAMA =
      new ProgramaVista(
          SISTEMAS, "Ingeniería de Sistemas y Computación", "0000", "Facultad de Ingeniería");

  private static final List<String> CATEGORIAS =
      List.of(
          "Componentes y créditos",
          "Materias",
          "Agrupaciones",
          "Prerrequisitos y habilitación",
          "Equivalencias",
          "Libre elección",
          "Carga mínima o máxima por periodo",
          "Requisitos de grado",
          "Otra");

  private static final ConsolidadoVista CONSOLIDADO = consolidado();

  private static final ReglaVista REGLA_QUE_YA_NO_RIGE =
      new ReglaVista(
          ID_YA_NO_RIGE,
          "Regla de prueba: el máximo era de 20 créditos por periodo.",
          Optional.of(fuente("0", "art. 4")),
          EstadoRegla.YA_NO_RIGE,
          false,
          ClasificacionRegla.DEL_PLAN,
          Optional.of(LocalDate.of(2020, 1, 1)),
          Optional.of(LocalDate.of(2025, 12, 31)));

  private static final ConsolidadoVista CONSOLIDADO_SIN_REGLAS =
      new ConsolidadoVista(SISTEMAS, 1, LocalDate.of(2026, 10, 1), Map.of());

  private final boolean conReglas;

  /**
   * Exigencia de libre elección configurable (UC03-HU03, Requisito 3.3). Por defecto ausente, para
   * que las pruebas que no la usan no la vean; las pruebas 8.2 y 8.5 la fijan con {@link
   * #conExigenciaDeLibreEleccion(Creditos)} o {@link #sinExigenciaDeLibreEleccion()}.
   */
  private Optional<Creditos> exigenciaDeLibreEleccion = Optional.empty();

  private ConsultaNormativaFalsa(boolean conReglas) {
    this.conReglas = conReglas;
  }

  /**
   * Fija una exigencia de libre elección presente (UC03-HU03, Requisito 3.3, prueba 8.2) y devuelve
   * esta fachada para encadenar.
   */
  public ConsultaNormativaFalsa conExigenciaDeLibreEleccion(Creditos exigencia) {
    this.exigenciaDeLibreEleccion = Optional.of(exigencia);
    return this;
  }

  /**
   * Deja la exigencia de libre elección ausente (UC03-HU03, Requisito 4, prueba 8.5) y devuelve
   * esta fachada para encadenar.
   */
  public ConsultaNormativaFalsa sinExigenciaDeLibreEleccion() {
    this.exigenciaDeLibreEleccion = Optional.empty();
    return this;
  }

  private static ConsolidadoVista consolidado() {
    Map<String, List<ReglaVista>> porCategoria = new LinkedHashMap<>();
    porCategoria.put(
        "Carga mínima o máxima por periodo",
        List.of(
            new ReglaVista(
                ID_CARGA,
                "Regla de prueba: el mínimo es de 10 créditos por periodo.",
                Optional.of(fuente("1", "art. 1")),
                EstadoRegla.VIGENTE,
                false,
                ClasificacionRegla.DEL_PLAN)));
    porCategoria.put(
        "Prerrequisitos y habilitación",
        List.of(
            new ReglaVista(
                ID_PRERREQUISITO,
                "Regla de prueba: la materia B exige haber aprobado la materia A.",
                Optional.of(fuente("1", "art. 2")),
                EstadoRegla.VIGENTE,
                false,
                ClasificacionRegla.DEL_PLAN)));
    porCategoria.put(
        "Otra",
        List.of(
            new ReglaVista(
                ID_TEMPORAL,
                "Regla de prueba: medida temporal para el periodo 2026-2.",
                Optional.of(fuente("2", "art. 1")),
                EstadoRegla.VIGENTE,
                true,
                ClasificacionRegla.INFORMATIVA)));
    return new ConsolidadoVista(SISTEMAS, 1, LocalDate.of(2026, 10, 1), porCategoria);
  }

  private static ReglaCompletaVista completa(
      ReglaVista regla, Optional<String> enlace, List<EslabonVista> cadena) {
    return new ReglaCompletaVista(
        regla.id(),
        regla.enunciado(),
        regla.fuente().map(f -> new FuenteVista(f.norma(), f.articulo(), enlace)),
        regla.estado(),
        regla.temporal(),
        regla.clasificacion(),
        ID_CARGA.equals(regla.id())
            ? Optional.of(new Momento.EnPeriodo(new PeriodoAcademico(2026, ParteDelAnio.PRIMERO)))
            : Optional.of(new Momento.EnFecha(LocalDate.of(2026, 1, 15))),
        regla.temporal()
            ? Optional.of(new Momento.EnFecha(LocalDate.of(2026, 12, 31)))
            : Optional.empty(),
        Optional.of(TipoAlcance.PROGRAMAS),
        Optional.of("Ingeniería de Sistemas y Computación (de prueba)"),
        cadena);
  }

  private static EslabonVista eslabon(
      Optional<TipoDeCambio> cambio, String numero, int mes, boolean rige) {
    return new EslabonVista(cambio, fuente(numero, "art. 1"), LocalDate.of(2026, mes, 1), rige);
  }

  private static FuenteVista fuente(String numero, String articulo) {
    return new FuenteVista(
        new NormaVista(
            TipoNorma.ACUERDO, numero, 2026, "Consejo de Facultad de Ingeniería (de prueba)"),
        articulo,
        Optional.empty());
  }

  private static Optional<ReglaCompletaVista> reglaCompleta(ReglaId id) {
    return CONSOLIDADO.reglasPorCategoria().values().stream()
        .flatMap(List::stream)
        .filter(regla -> regla.id().equals(id))
        .findFirst()
        .map(
            regla -> {
              if (ID_CARGA.equals(id)) {
                return completa(regla, Optional.empty(), List.of());
              }
              if (ID_PRERREQUISITO.equals(id)) {
                return completa(regla, Optional.of(ENLACE), List.of());
              }
              return completa(
                  regla,
                  Optional.empty(),
                  List.of(
                      eslabon(Optional.empty(), "2", 1, false),
                      eslabon(Optional.of(TipoDeCambio.MODIFICA), "3", 6, true)));
            });
  }

  /** La fachada con el programa de prueba y sus tres reglas. */
  public static ConsultaNormativaFalsa conReglas() {
    return new ConsultaNormativaFalsa(true);
  }

  /**
   * La fachada con el programa de prueba y una versión vigente del consolidado sin reglas cargadas
   * (UC06 ext. 4a).
   */
  public static ConsultaNormativaFalsa sinReglas() {
    return new ConsultaNormativaFalsa(false);
  }

  @Override
  public List<ProgramaVista> programas() {
    return List.of(PROGRAMA);
  }

  @Override
  public Optional<ProgramaVista> programa(ProgramaId id) {
    return SISTEMAS.equals(id) ? Optional.of(PROGRAMA) : Optional.empty();
  }

  @Override
  public Optional<ConsolidadoVista> consolidadoVigente(ProgramaId id) {
    if (!SISTEMAS.equals(id)) {
      return Optional.empty();
    }
    return Optional.of(conReglas ? CONSOLIDADO : CONSOLIDADO_SIN_REGLAS);
  }

  @Override
  public Optional<ConsolidadoVista> buscarReglas(ProgramaId id, BusquedaDeReglas busqueda) {
    if (!SISTEMAS.equals(id)) {
      return Optional.empty();
    }
    if (!conReglas) {
      return Optional.of(CONSOLIDADO_SIN_REGLAS);
    }
    Map<String, List<ReglaVista>> porCategoria = new LinkedHashMap<>();
    for (String categoria : CONSOLIDADO.reglasPorCategoria().keySet()) {
      List<ReglaVista> encontradas =
          Stream.concat(
                  CONSOLIDADO.reglasPorCategoria().getOrDefault(categoria, List.of()).stream(),
                  "Otra".equals(categoria) ? Stream.of(REGLA_QUE_YA_NO_RIGE) : Stream.empty())
              .filter(regla -> coincide(regla, categoria, busqueda))
              .toList();
      if (!encontradas.isEmpty()) {
        porCategoria.put(categoria, encontradas);
      }
    }
    return Optional.of(new ConsolidadoVista(SISTEMAS, 1, LocalDate.of(2026, 10, 1), porCategoria));
  }

  @Override
  public List<String> categoriasDeReglas() {
    return CATEGORIAS;
  }

  private static boolean coincide(ReglaVista regla, String categoria, BusquedaDeReglas busqueda) {
    boolean delEstado =
        busqueda
            .estado()
            .map(pedido -> pedido == regla.estado())
            .orElse(regla.estado() != EstadoRegla.YA_NO_RIGE);
    return delEstado
        && busqueda.categoria().map(categoria::equals).orElse(true)
        && busqueda
            .texto()
            .map(texto -> regla.enunciado().toLowerCase().contains(texto.toLowerCase()))
            .orElse(true);
  }

  @Override
  public Optional<ReglaCompletaVista> regla(ProgramaId programa, ReglaId regla) {
    if (!SISTEMAS.equals(programa) || !conReglas) {
      return Optional.empty();
    }
    return reglaCompleta(regla);
  }

  @Override
  public Optional<RestriccionesDeMateriaVista> restriccionesDe(
      ProgramaId programa, CodigoMateria materia) {
    if (!SISTEMAS.equals(programa) || !conReglas) {
      return Optional.empty();
    }
    if (MATERIA_SIN_RESTRICCIONES.equals(materia)) {
      return Optional.of(restriccionesDeLaMateria(materia, "Materia A", List.of()));
    }
    if (MATERIA_CON_RESTRICCIONES.equals(materia)) {
      ExpresionVista.Materia materiaA = materiaDePrueba("2000001", "Materia A");
      return Optional.of(
          restriccionesDeLaMateria(
              materia,
              "Materia B",
              List.of(
                  restriccion(
                      ID_PRERREQUISITO,
                      TipoDeRestriccion.PRERREQUISITO,
                      "Regla de prueba: la materia B exige haber aprobado la materia A.",
                      materiaA,
                      Optional.of(fuente("1", "art. 2"))),
                  restriccion(
                      ID_PRERREQUISITO_SIN_FUENTE,
                      TipoDeRestriccion.PRERREQUISITO,
                      "Regla de prueba: la materia B exige la materia C o la materia D.",
                      new ExpresionVista.AlgunaDe(
                          List.of(
                              materiaDePrueba("2000003", "Materia C"),
                              materiaDePrueba("2000004", "Materia D"))),
                      Optional.empty()),
                  restriccion(
                      ID_CORREQUISITO,
                      TipoDeRestriccion.CORREQUISITO,
                      "Regla de prueba: la materia B se cursa con la materia A o después.",
                      materiaA,
                      Optional.of(fuente("1", "art. 3"))))));
    }
    if (MATERIA_CON_ESTADOS.equals(materia)) {
      ExpresionVista.Materia materiaA = materiaDePrueba("2000001", "Materia A");
      return Optional.of(
          restriccionesDeLaMateria(
              materia,
              "Materia G",
              List.of(
                  restriccion(
                      new ReglaId(new UUID(0, 18)),
                      TipoDeRestriccion.PRERREQUISITO,
                      "Regla de prueba: la materia G exige la materia A desde 2027.",
                      materiaA,
                      Optional.of(fuente("1", "art. 4")),
                      EstadoRegla.PROGRAMADA,
                      false,
                      Optional.of(LocalDate.of(2027, 1, 15)),
                      Optional.empty()),
                  restriccion(
                      new ReglaId(new UUID(0, 19)),
                      TipoDeRestriccion.PRERREQUISITO,
                      "Regla de prueba: la materia G exige la materia A, y está en revisión.",
                      materiaA,
                      Optional.of(fuente("1", "art. 5")),
                      EstadoRegla.EN_REVISION,
                      false,
                      Optional.of(LocalDate.of(2026, 1, 15)),
                      Optional.empty()),
                  restriccion(
                      new ReglaId(new UUID(0, 20)),
                      TipoDeRestriccion.CORREQUISITO,
                      "Regla de prueba: la materia G se cursa con la materia A hasta 2026.",
                      materiaA,
                      Optional.of(fuente("1", "art. 6")),
                      EstadoRegla.VIGENTE,
                      true,
                      Optional.of(LocalDate.of(2026, 1, 15)),
                      Optional.of(LocalDate.of(2026, 12, 31))))));
    }
    if (MATERIA_NO_CURSABLE.equals(materia)) {
      return Optional.of(
          new RestriccionesDeMateriaVista(
              SISTEMAS, 1, LocalDate.of(2026, 10, 1), materia, "Materia F", List.of(), true));
    }
    if (MATERIA_CON_HABILITACION.equals(materia)) {
      return Optional.of(
          restriccionesDeLaMateria(
              materia,
              "Materia E",
              List.of(
                  restriccion(
                      ID_HABILITACION,
                      TipoDeRestriccion.HABILITACION,
                      "Materia E: haber aprobado 40 créditos del Componente de Formación"
                          + " Disciplinar o Profesional.",
                      new ExpresionVista.Condicion(
                          "Materia E: haber aprobado 40 créditos del Componente de Formación"
                              + " Disciplinar o Profesional."),
                      Optional.of(fuente("1", "art. 2"))))));
    }
    return Optional.empty();
  }

  @Override
  public Optional<Creditos> exigenciaDeLibreEleccion(ProgramaId programa) {
    return SISTEMAS.equals(programa) ? exigenciaDeLibreEleccion : Optional.empty();
  }

  private static ExpresionVista.Materia materiaDePrueba(String codigo, String nombre) {
    return new ExpresionVista.Materia(new CodigoMateria(codigo), nombre);
  }

  private static RestriccionVista restriccion(
      ReglaId id,
      TipoDeRestriccion tipo,
      String enunciado,
      ExpresionVista exige,
      Optional<FuenteVista> fuente) {
    return restriccion(
        id,
        tipo,
        enunciado,
        exige,
        fuente,
        EstadoRegla.VIGENTE,
        false,
        Optional.of(LocalDate.of(2026, 1, 15)),
        Optional.empty());
  }

  private static RestriccionVista restriccion(
      ReglaId id,
      TipoDeRestriccion tipo,
      String enunciado,
      ExpresionVista exige,
      Optional<FuenteVista> fuente,
      EstadoRegla estado,
      boolean temporal,
      Optional<LocalDate> aplicaDesde,
      Optional<LocalDate> vigenteHasta) {
    return new RestriccionVista(
        id, tipo, enunciado, exige, fuente, estado, temporal, aplicaDesde, vigenteHasta);
  }

  private static RestriccionesDeMateriaVista restriccionesDeLaMateria(
      CodigoMateria materia, String nombre, List<RestriccionVista> restricciones) {
    return new RestriccionesDeMateriaVista(
        SISTEMAS, 1, LocalDate.of(2026, 10, 1), materia, nombre, restricciones);
  }
}
