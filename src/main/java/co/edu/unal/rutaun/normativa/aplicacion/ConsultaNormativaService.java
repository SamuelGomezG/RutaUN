package co.edu.unal.rutaun.normativa.aplicacion;

import co.edu.unal.rutaun.compartido.CodigoMateria;
import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.compartido.EstadoRegla;
import co.edu.unal.rutaun.compartido.Momento;
import co.edu.unal.rutaun.compartido.NormaId;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.compartido.ReglaId;
import co.edu.unal.rutaun.normativa.BusquedaDeReglas;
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
import co.edu.unal.rutaun.normativa.dominio.ComponenteDeLibreEleccion;
import co.edu.unal.rutaun.normativa.dominio.DatosDeRegla;
import co.edu.unal.rutaun.normativa.dominio.ExpresionDeMaterias;
import co.edu.unal.rutaun.normativa.dominio.Regla;
import co.edu.unal.rutaun.normativa.dominio.Vigencia;
import co.edu.unal.rutaun.normativa.persistencia.AlcanceJson;
import co.edu.unal.rutaun.normativa.persistencia.ColumnasDeMomento;
import co.edu.unal.rutaun.normativa.persistencia.NormaEntity;
import co.edu.unal.rutaun.normativa.persistencia.NormaRepository;
import co.edu.unal.rutaun.normativa.persistencia.ProgramaEntity;
import co.edu.unal.rutaun.normativa.persistencia.ProgramaRepository;
import co.edu.unal.rutaun.normativa.persistencia.ReglaEnVersionEntity;
import co.edu.unal.rutaun.normativa.persistencia.ReglaEntity;
import co.edu.unal.rutaun.normativa.persistencia.VersionDelConsolidadoRepository;
import co.edu.unal.rutaun.normativa.persistencia.VersionEntity;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import java.text.Collator;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementación de la fachada de consulta de Normativa (UC06-HU01-T4, #132): lee el consolidado
 * vigente de un programa y lo entrega como vistas, sin exponer el dominio ni las filas.
 *
 * <p>El consolidado vigente es la versión de mayor número del programa. Muestra las reglas
 * vigentes, programadas y en revisión, y deja fuera las que ya no rigen. Las agrupa por categoría
 * según el glosario («Regla») y, dentro de cada una, las ordena por fecha de expedición de su
 * norma, artículo, enunciado e identificador.
 *
 * <p>La búsqueda (UC06-HU02, #35) usa el mismo recorrido: filtra por texto, categoría y estado, y
 * solo con el estado «ya no rige» incluye las que ya no rigen.
 *
 * <p>La regla completa sí abre las que ya no rigen, con ese estado: son las que la cadena de normas
 * explica.
 *
 * <p>Es solo de lectura: no publica eventos ni guarda nada. El incidente de un consolidado sin
 * reglas lo publica el orquestador de UC06.
 */
@Service
@Transactional(readOnly = true)
public class ConsultaNormativaService implements ConsultaNormativaFacade {

  static final String COMPONENTES_Y_CREDITOS = "Componentes y créditos";
  static final String MATERIAS = "Materias";
  static final String AGRUPACIONES = "Agrupaciones";
  static final String PRERREQUISITOS_Y_HABILITACION = "Prerrequisitos y habilitación";
  static final String EQUIVALENCIAS = "Equivalencias";
  static final String LIBRE_ELECCION = "Libre elección";
  static final String CARGA_POR_PERIODO = "Carga mínima o máxima por periodo";
  static final String REQUISITOS_DE_GRADO = "Requisitos de grado";
  static final String OTRA = "Otra";

  /** Las categorías en el orden del glosario. */
  private static final List<String> ORDEN_DE_CATEGORIAS =
      List.of(
          COMPONENTES_Y_CREDITOS,
          MATERIAS,
          AGRUPACIONES,
          PRERREQUISITOS_Y_HABILITACION,
          EQUIVALENCIAS,
          LIBRE_ELECCION,
          CARGA_POR_PERIODO,
          REQUISITOS_DE_GRADO,
          OTRA);

  /** Una regla lista para mostrar, con lo que hace falta para ordenarla. */
  record Entrada(
      String categoria, LocalDate expedicion, String articulo, UUID id, ReglaVista vista) {}

  /** Orden del español, que no separa las letras con tilde. */
  private static final Collator ORDEN_DE_TEXTO = Collator.getInstance(Locale.forLanguageTag("es"));

  /**
   * Orden de las reglas de una categoría: fecha de expedición de la norma (la más antigua primero;
   * sin norma, al final), artículo (por su número), enunciado e identificador.
   */
  static final Comparator<Entrada> ORDEN_DE_REGLAS =
      Comparator.comparing(Entrada::expedicion, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(Entrada::articulo, OrdenDeArticulos.INSTANCIA)
          .thenComparing(entrada -> entrada.vista().enunciado(), ORDEN_DE_TEXTO)
          .thenComparing(Entrada::id);

  private final ProgramaRepository programas;
  private final VersionDelConsolidadoRepository versiones;
  private final NormaRepository normas;

  /** Crea el servicio con los repositorios de los que lee. */
  public ConsultaNormativaService(
      ProgramaRepository programas,
      VersionDelConsolidadoRepository versiones,
      NormaRepository normas) {
    this.programas = ArgumentChecks.obligatorio(programas, "programas");
    this.versiones = ArgumentChecks.obligatorio(versiones, "versiones");
    this.normas = ArgumentChecks.obligatorio(normas, "normas");
  }

  @Override
  public List<ProgramaVista> programas() {
    return programas.findAll().stream()
        .filter(programa -> versiones.existsByProgramaId(programa.getId()))
        .map(ConsultaNormativaService::aVista)
        .sorted(Comparator.comparing(ProgramaVista::nombre, ORDEN_DE_TEXTO))
        .toList();
  }

  @Override
  public Optional<ProgramaVista> programa(ProgramaId id) {
    ArgumentChecks.obligatorio(id, "id");
    return programas.findById(id.valor()).map(ConsultaNormativaService::aVista);
  }

  @Override
  public Optional<ConsolidadoVista> consolidadoVigente(ProgramaId id) {
    return buscarReglas(id, BusquedaDeReglas.TODAS);
  }

  @Override
  public Optional<ConsolidadoVista> buscarReglas(ProgramaId id, BusquedaDeReglas busqueda) {
    ArgumentChecks.obligatorio(id, "id");
    ArgumentChecks.obligatorio(busqueda, "busqueda");
    return versiones
        .findTopByProgramaIdOrderByNumeroDesc(id.valor())
        .map(version -> aConsolidado(id, version, busqueda));
  }

  @Override
  public List<String> categoriasDeReglas() {
    return ORDEN_DE_CATEGORIAS;
  }

  @Override
  public Optional<ReglaCompletaVista> regla(ProgramaId programa, ReglaId id) {
    ArgumentChecks.obligatorio(programa, "programa");
    ArgumentChecks.obligatorio(id, "id");
    Optional<VersionEntity> version =
        versiones.findTopByProgramaIdOrderByNumeroDesc(programa.valor());
    List<NormaEntity> normasDeLaRegla = normas.findDeLasReglas(List.of(id.valor()));
    if (version.isEmpty() || normasDeLaRegla.isEmpty()) {
      return Optional.empty();
    }
    Map<UUID, ReglaEntity> reglasPorId = new HashMap<>();
    Map<UUID, NormaEntity> normaDeLaRegla = new HashMap<>();
    for (NormaEntity norma : normasDeLaRegla) {
      agregarReglas(norma, reglasPorId, normaDeLaRegla);
    }
    ReglaEntity fila = reglasPorId.get(id.valor());
    if (fila == null) {
      return Optional.empty();
    }
    List<ReglaEntity> linaje = linajeDeLaRegla(fila, reglasPorId, normaDeLaRegla);

    Set<UUID> idsDelLinaje = linaje.stream().map(ReglaEntity::getId).collect(Collectors.toSet());
    Map<UUID, EstadoRegla> estados = new HashMap<>();
    for (ReglaEnVersionEntity enVersion : version.get().getReglasEnVersion()) {
      if (idsDelLinaje.contains(enVersion.getReglaId())) {
        estados.put(enVersion.getReglaId(), EstadoRegla.valueOf(enVersion.getEstado()));
      }
    }
    EstadoRegla estado = estados.get(fila.getId());
    if (estado == null) {
      return Optional.empty();
    }
    List<ReglaEntity> deLaVersion =
        linaje.stream().filter(regla -> estados.containsKey(regla.getId())).toList();

    NormaEntity norma = normaDeLaRegla.get(fila.getId());
    Regla regla = ReglaMapper.aDominio(fila, new NormaId(norma.getId()));
    return Optional.of(
        new ReglaCompletaVista(
            regla.id(),
            regla.enunciado(),
            Optional.ofNullable(norma).map(n -> aFuente(n, regla.fuente().articulo())),
            estado,
            esTemporal(
                regla.vigenciaPropia(),
                MomentoEnColumnas.aMomento(norma == null ? null : norma.getVigenteHasta())),
            regla.clasificacion(),
            Optional.ofNullable(fila.getVigenteDesde())
                .map(MomentoEnColumnas::aMomento)
                .or(
                    () ->
                        Optional.ofNullable(norma)
                            .map(NormaEntity::getAplicaDesde)
                            .map(MomentoEnColumnas::aMomento)),
            Optional.ofNullable(fila.getVigenteHasta())
                .map(MomentoEnColumnas::aMomento)
                .or(
                    () ->
                        Optional.ofNullable(norma)
                            .map(NormaEntity::getVigenteHasta)
                            .map(MomentoEnColumnas::aMomento)),
            Optional.ofNullable(norma).map(n -> TipoAlcance.valueOf(n.getTipoAlcance())),
            Optional.ofNullable(norma)
                .map(NormaEntity::getAlcanceDetalle)
                .flatMap(ConsultaNormativaService::textoDelAlcance),
            cadenaDeNormas(deLaVersion, estados, normaDeLaRegla)));
  }

  @Override
  public Optional<RestriccionesDeMateriaVista> restriccionesDe(
      ProgramaId programa, CodigoMateria materia) {
    ArgumentChecks.obligatorio(programa, "programa");
    ArgumentChecks.obligatorio(materia, "materia");
    Optional<VersionEntity> encontrada =
        versiones.findTopByProgramaIdOrderByNumeroDesc(programa.valor());
    if (encontrada.isEmpty()) {
      return Optional.empty();
    }
    VersionEntity version = encontrada.get();
    Map<UUID, EstadoRegla> estados = new HashMap<>();
    for (ReglaEnVersionEntity fila : version.getReglasEnVersion()) {
      EstadoRegla estado = EstadoRegla.valueOf(fila.getEstado());
      if (seMuestra(estado)) {
        estados.put(fila.getReglaId(), estado);
      }
    }
    Map<UUID, ReglaEntity> reglasPorId = new HashMap<>();
    Map<UUID, NormaEntity> normaDeLaRegla = new HashMap<>();
    for (NormaEntity norma : normas.findDeLasReglas(estados.keySet())) {
      agregarReglas(norma, reglasPorId, normaDeLaRegla);
    }

    List<NombreDeMateria.Candidato> nombrados = new ArrayList<>();
    List<RestriccionDeLaMateria> candidatas = new ArrayList<>();
    for (Map.Entry<UUID, EstadoRegla> enVersion : estados.entrySet()) {
      ReglaEntity fila = reglasPorId.get(enVersion.getKey());
      NormaEntity norma = normaDeLaRegla.get(enVersion.getKey());
      if (fila == null || norma == null) {
        continue;
      }
      Regla regla = ReglaMapper.aDominio(fila, new NormaId(norma.getId()));
      switch (regla.datos()) {
        case DatosDeRegla.DeMateria d ->
            nombrados.add(
                new NombreDeMateria.Candidato(
                    d.materia().codigo(),
                    d.materia().nombre(),
                    estados.get(fila.getId()),
                    norma.getFechaExpedicion(),
                    fila.getId()));
        case DatosDeRegla.DePrerrequisito d ->
            candidatas.add(
                new RestriccionDeLaMateria(
                    TipoDeRestriccion.PRERREQUISITO,
                    d.prerrequisito().materia(),
                    d.prerrequisito().expresion(),
                    fila,
                    regla,
                    estados.get(fila.getId()),
                    norma));
        case DatosDeRegla.DeCorrequisito d ->
            candidatas.add(
                new RestriccionDeLaMateria(
                    TipoDeRestriccion.CORREQUISITO,
                    d.correquisito().materia(),
                    d.correquisito().expresion(),
                    fila,
                    regla,
                    estados.get(fila.getId()),
                    norma));
        case DatosDeRegla.DeHabilitacion d ->
            candidatas.add(
                new RestriccionDeLaMateria(
                    TipoDeRestriccion.HABILITACION,
                    d.regla().materia(),
                    null,
                    fila,
                    regla,
                    estados.get(fila.getId()),
                    norma));
        default -> {}
      }
    }
    Map<CodigoMateria, String> nombres = NombreDeMateria.elegir(nombrados);
    if (!nombres.containsKey(materia)) {
      return Optional.empty();
    }
    // Una materia que la malla no nombra (un prerrequisito que apunta a otra que no rige, UC05
    // ext. 3b) se muestra con su código: el incidente de ese caso es de otra historia.
    Function<CodigoMateria, String> nombre = codigo -> nombres.getOrDefault(codigo, codigo.valor());
    List<RestriccionVista> restricciones =
        candidatas.stream()
            .filter(candidata -> candidata.materia().equals(materia))
            .sorted(Comparator.comparing(RestriccionDeLaMateria::clave, OrdenDeRestricciones.ORDEN))
            .flatMap(candidata -> candidata.aVista(nombre).stream())
            .toList();
    // Solo cuentan las reglas que ya rigen: una programada o en revisión se muestra sin evaluarla
    // (ext. 4e), así que tampoco puede decir que la materia no se puede cursar.
    boolean noCursable =
        candidatas.stream()
            .filter(candidata -> candidata.materia().equals(materia))
            .filter(candidata -> candidata.estado() == EstadoRegla.VIGENTE)
            .filter(candidata -> candidata.tipo() == TipoDeRestriccion.PRERREQUISITO)
            .anyMatch(candidata -> ExpresionAVista.noSePuedeCumplir(candidata.expresion()));
    return Optional.of(
        new RestriccionesDeMateriaVista(
            programa,
            version.getNumero(),
            version.getFecha(),
            materia,
            nombres.get(materia),
            restricciones,
            noCursable));
  }

  @Override
  public Optional<Creditos> exigenciaDeLibreEleccion(ProgramaId programa) {
    ArgumentChecks.obligatorio(programa, "programa");
    Optional<VersionEntity> encontrada =
        versiones.findTopByProgramaIdOrderByNumeroDesc(programa.valor());
    if (encontrada.isEmpty()) {
      return Optional.empty();
    }
    VersionEntity version = encontrada.get();
    Map<UUID, EstadoRegla> estados = new HashMap<>();
    for (ReglaEnVersionEntity fila : version.getReglasEnVersion()) {
      EstadoRegla estado = EstadoRegla.valueOf(fila.getEstado());
      if (seMuestra(estado)) {
        estados.put(fila.getReglaId(), estado);
      }
    }
    Map<UUID, ReglaEntity> reglasPorId = new HashMap<>();
    Map<UUID, NormaEntity> normaDeLaRegla = new HashMap<>();
    for (NormaEntity norma : normas.findDeLasReglas(estados.keySet())) {
      agregarReglas(norma, reglasPorId, normaDeLaRegla);
    }
    for (UUID idRegla : estados.keySet()) {
      ReglaEntity fila = reglasPorId.get(idRegla);
      NormaEntity norma = normaDeLaRegla.get(idRegla);
      if (fila == null || norma == null) {
        continue;
      }
      Regla regla = ReglaMapper.aDominio(fila, new NormaId(norma.getId()));
      if (regla.datos() instanceof DatosDeRegla.DeComponente datos
          && datos.componente() instanceof ComponenteDeLibreEleccion componente) {
        return Optional.of(componente.exigencia().exigidos());
      }
    }
    return Optional.empty();
  }

  /**
   * Un prerrequisito, un correquisito o una regla de habilitación del consolidado, con lo que hace
   * falta para mostrarlo. La habilitación no tiene expresión de materias: va con {@code null} y se
   * muestra con el enunciado de la regla.
   */
  private record RestriccionDeLaMateria(
      TipoDeRestriccion tipo,
      CodigoMateria materia,
      ExpresionDeMaterias expresion,
      ReglaEntity fila,
      Regla regla,
      EstadoRegla estado,
      NormaEntity norma) {

    LocalDate expedicion() {
      return norma == null ? null : norma.getFechaExpedicion();
    }

    String articulo() {
      return regla.fuente().articulo();
    }

    UUID id() {
      return fila.getId();
    }

    OrdenDeRestricciones.Clave clave() {
      return new OrdenDeRestricciones.Clave(tipo, expedicion(), articulo(), id());
    }

    /** La vista de la restricción; vacía si solo menciona materias externas (ext. 4k). */
    Optional<RestriccionVista> aVista(Function<CodigoMateria, String> nombre) {
      Optional<ExpresionVista> exigencia =
          expresion == null
              ? Optional.of(new ExpresionVista.Condicion(regla.enunciado()))
              : ExpresionAVista.aVista(expresion, nombre);
      return exigencia.map(
          exige ->
              new RestriccionVista(
                  regla.id(),
                  tipo,
                  regla.enunciado(),
                  exige,
                  Optional.ofNullable(norma).map(n -> aFuente(n, regla.fuente().articulo())),
                  estado,
                  esTemporal(
                      regla.vigenciaPropia(),
                      MomentoEnColumnas.aMomento(norma == null ? null : norma.getVigenteHasta())),
                  aplicaDesde(fila, norma),
                  vigenteHasta(fila, norma)));
    }
  }

  /**
   * La regla y todas las que la rodean por afectaciones: las que ella afecta, hacia arriba hasta la
   * que la expidió, y todas las que afectan a cada una, hacia abajo. Así la cadena es la misma se
   * abra la regla que se abra: la original, la que la modifica o una modificatoria de la
   * modificatoria.
   */
  private List<ReglaEntity> linajeDeLaRegla(
      ReglaEntity fila, Map<UUID, ReglaEntity> reglasPorId, Map<UUID, NormaEntity> normaDeLaRegla) {
    Map<UUID, ReglaEntity> linaje = new LinkedHashMap<>();
    linaje.put(fila.getId(), fila);
    UUID idDeLaAfectada = fila.getReglaAfectadaId();
    while (idDeLaAfectada != null && !linaje.containsKey(idDeLaAfectada)) {
      ReglaEntity afectada = reglasPorId.get(idDeLaAfectada);
      if (afectada == null) {
        Optional<ReglaEntity> encontrada = buscarRegla(idDeLaAfectada, reglasPorId, normaDeLaRegla);
        if (encontrada.isEmpty()) {
          break;
        }
        afectada = encontrada.get();
      }
      linaje.put(idDeLaAfectada, afectada);
      idDeLaAfectada = afectada.getReglaAfectadaId();
    }
    Deque<ReglaEntity> pendientes = new ArrayDeque<>(linaje.values());
    while (!pendientes.isEmpty()) {
      for (ReglaEntity afectante :
          reglasQueAfectanA(pendientes.poll().getId(), reglasPorId, normaDeLaRegla)) {
        if (linaje.putIfAbsent(afectante.getId(), afectante) == null) {
          pendientes.add(afectante);
        }
      }
    }
    return new ArrayList<>(linaje.values());
  }

  /** Trae la norma que contiene esa regla y registra todas sus reglas. */
  private Optional<ReglaEntity> buscarRegla(
      UUID reglaId, Map<UUID, ReglaEntity> reglasPorId, Map<UUID, NormaEntity> normaDeLaRegla) {
    for (NormaEntity norma : normas.findDeLasReglas(List.of(reglaId))) {
      agregarReglas(norma, reglasPorId, normaDeLaRegla);
    }
    return Optional.ofNullable(reglasPorId.get(reglaId));
  }

  /** Las reglas que afectan a esa regla; la norma trae también las que no. */
  private List<ReglaEntity> reglasQueAfectanA(
      UUID reglaId, Map<UUID, ReglaEntity> reglasPorId, Map<UUID, NormaEntity> normaDeLaRegla) {
    List<ReglaEntity> afectantes = new ArrayList<>();
    for (NormaEntity norma : normas.findDeLasReglasQueAfectanA(reglaId)) {
      agregarReglas(norma, reglasPorId, normaDeLaRegla);
      for (ReglaEntity regla : norma.getReglas()) {
        if (reglaId.equals(regla.getReglaAfectadaId())) {
          afectantes.add(regla);
        }
      }
    }
    return afectantes;
  }

  private static void agregarReglas(
      NormaEntity norma,
      Map<UUID, ReglaEntity> reglasPorId,
      Map<UUID, NormaEntity> normaDeLaRegla) {
    for (ReglaEntity regla : norma.getReglas()) {
      reglasPorId.put(regla.getId(), regla);
      normaDeLaRegla.put(regla.getId(), norma);
    }
  }

  /**
   * El texto con el que la norma fija su alcance. La columna guarda un JSON ({@link AlcanceJson});
   * si no trae texto o su esquema no es el conocido, no hay nada que mostrar.
   */
  private static Optional<String> textoDelAlcance(AlcanceJson detalle) {
    if (detalle.esquema() != AlcanceJson.ESQUEMA) {
      return Optional.empty();
    }
    return Optional.ofNullable(detalle.texto()).filter(texto -> !texto.isBlank());
  }

  /**
   * Las normas de la regla y de las que la rodean por afectaciones (ver {@link #linajeDeLaRegla}),
   * de la más antigua a la más reciente (UC06 ext. 8a). Con la misma fecha, primero la que expidió
   * la regla y luego por artículo. Marca como «rige» la regla que está vigente en el consolidado;
   * deja fuera las reglas que no están en la versión del programa y las que no tienen norma.
   */
  private static List<EslabonVista> cadenaDeNormas(
      List<ReglaEntity> deLaVersion,
      Map<UUID, EstadoRegla> estados,
      Map<UUID, NormaEntity> normaDeLaRegla) {
    List<EslabonVista> cadena = new ArrayList<>();
    for (ReglaEntity regla : deLaVersion) {
      NormaEntity norma = normaDeLaRegla.get(regla.getId());
      if (norma != null) {
        cadena.add(aEslabon(regla, norma, estados));
      }
    }
    cadena.sort(
        Comparator.comparing(EslabonVista::fechaExpedicion)
            .thenComparing(eslabon -> eslabon.cambio().isPresent())
            .thenComparing(eslabon -> eslabon.fuente().articulo(), OrdenDeArticulos.INSTANCIA));
    return cadena;
  }

  private static EslabonVista aEslabon(
      ReglaEntity fila, NormaEntity norma, Map<UUID, EstadoRegla> estados) {
    Optional<TipoDeCambio> cambio =
        fila.getReglaAfectadaId() == null
            ? Optional.empty()
            : Optional.ofNullable(fila.getTipoAfectacion()).map(TipoDeCambio::valueOf);
    return new EslabonVista(
        cambio,
        aFuente(norma, fila.getFuente()),
        norma.getFechaExpedicion(),
        estados.get(fila.getId()) == EstadoRegla.VIGENTE);
  }

  private ConsolidadoVista aConsolidado(
      ProgramaId programa, VersionEntity version, BusquedaDeReglas busqueda) {
    Map<UUID, EstadoRegla> estados = new HashMap<>();
    for (ReglaEnVersionEntity fila : version.getReglasEnVersion()) {
      EstadoRegla estado = EstadoRegla.valueOf(fila.getEstado());
      if (seBusca(estado, busqueda)) {
        estados.put(fila.getReglaId(), estado);
      }
    }
    Map<UUID, ReglaEntity> reglasPorId = new HashMap<>();
    Map<UUID, NormaEntity> normaDeLaRegla = new HashMap<>();
    for (NormaEntity norma : normas.findDeLasReglas(estados.keySet())) {
      agregarReglas(norma, reglasPorId, normaDeLaRegla);
    }

    List<Entrada> entradas = new ArrayList<>();
    for (Map.Entry<UUID, EstadoRegla> enVersion : estados.entrySet()) {
      ReglaEntity fila = reglasPorId.get(enVersion.getKey());
      NormaEntity norma = normaDeLaRegla.get(enVersion.getKey());
      if (fila != null && norma != null) {
        entradas.add(aEntrada(fila, enVersion.getValue(), norma));
      }
    }
    entradas.sort(ORDEN_DE_REGLAS);

    Map<String, List<ReglaVista>> porCategoria = new LinkedHashMap<>();
    for (String categoria : ORDEN_DE_CATEGORIAS) {
      List<ReglaVista> deLaCategoria =
          entradas.stream()
              .filter(entrada -> entrada.categoria().equals(categoria))
              .filter(entrada -> coincide(entrada, busqueda))
              .map(Entrada::vista)
              .toList();
      if (!deLaCategoria.isEmpty()) {
        porCategoria.put(categoria, deLaCategoria);
      }
    }
    return new ConsolidadoVista(programa, version.getNumero(), version.getFecha(), porCategoria);
  }

  /**
   * Fecha desde la que rige la regla: la de su vigencia propia o, si no la tiene, la de su norma.
   */
  private static Optional<LocalDate> aplicaDesde(ReglaEntity fila, NormaEntity norma) {
    return fechaDe(
        Optional.ofNullable(fila.getVigenteDesde())
            .or(() -> Optional.ofNullable(norma).map(NormaEntity::getAplicaDesde)));
  }

  /**
   * Fecha hasta la que rige la regla: la de su vigencia propia o, si no la tiene, la de su norma.
   */
  private static Optional<LocalDate> vigenteHasta(ReglaEntity fila, NormaEntity norma) {
    return fechaDe(
        Optional.ofNullable(fila.getVigenteHasta())
            .or(() -> Optional.ofNullable(norma).map(NormaEntity::getVigenteHasta)));
  }

  private static Optional<LocalDate> fechaDe(Optional<ColumnasDeMomento> columnas) {
    return columnas
        .map(MomentoEnColumnas::aMomento)
        .flatMap(
            momento ->
                momento instanceof Momento.EnFecha enFecha
                    ? Optional.of(enFecha.fecha())
                    : Optional.empty());
  }

  private static Entrada aEntrada(ReglaEntity fila, EstadoRegla estado, NormaEntity norma) {
    Regla regla = ReglaMapper.aDominio(fila, new NormaId(norma.getId()));
    boolean temporal =
        esTemporal(
            regla.vigenciaPropia(),
            MomentoEnColumnas.aMomento(norma == null ? null : norma.getVigenteHasta()));
    ReglaVista vista =
        new ReglaVista(
            regla.id(),
            regla.enunciado(),
            Optional.ofNullable(norma).map(n -> aFuente(n, regla.fuente().articulo())),
            estado,
            temporal,
            regla.clasificacion(),
            aplicaDesde(fila, norma),
            vigenteHasta(fila, norma));
    return new Entrada(
        categoria(regla.datos()),
        norma == null ? null : norma.getFechaExpedicion(),
        regla.fuente().articulo(),
        fila.getId(),
        vista);
  }

  /**
   * Si la búsqueda recorre las reglas con este estado: las que tienen el estado pedido o, sin
   * estado, las que muestra el listado normal ({@link #seMuestra}).
   */
  static boolean seBusca(EstadoRegla estado, BusquedaDeReglas busqueda) {
    return busqueda.estado().map(pedido -> pedido == estado).orElseGet(() -> seMuestra(estado));
  }

  /** Si la regla cumple el texto y la categoría de la búsqueda; el estado ya se filtró antes. */
  private static boolean coincide(Entrada entrada, BusquedaDeReglas busqueda) {
    return busqueda.categoria().map(entrada.categoria()::equals).orElse(true)
        && busqueda
            .texto()
            .map(texto -> TextoDeBusqueda.coincide(entrada.vista(), texto))
            .orElse(true);
  }

  /**
   * Si la consulta muestra una regla en este estado. El {@code switch} es exhaustivo: si se agrega
   * un estado, no compila hasta decidir si se muestra.
   */
  static boolean seMuestra(EstadoRegla estado) {
    return switch (estado) {
      case VIGENTE, PROGRAMADA, EN_REVISION -> true;
      case YA_NO_RIGE -> false;
    };
  }

  /**
   * Si la regla es temporal: su vigencia propia tiene un «vigente hasta», o lo tiene su norma
   * (glosario, «Vigencia»).
   *
   * @param vigenciaPropia vigencia de la regla, si tiene una propia
   * @param vigenteHastaDeLaNorma momento hasta el que rige la norma; {@code null} si no lo tiene o
   *     la regla no tiene norma
   */
  static boolean esTemporal(Optional<Vigencia> vigenciaPropia, Momento vigenteHastaDeLaNorma) {
    return vigenciaPropia.map(Vigencia::esTemporal).orElse(false) || vigenteHastaDeLaNorma != null;
  }

  private static FuenteVista aFuente(NormaEntity norma, String articulo) {
    return new FuenteVista(
        new NormaVista(
            TipoNorma.valueOf(norma.getTipo()),
            norma.getNumero(),
            norma.getAnio(),
            norma.getOrganoNombre()),
        articulo,
        Optional.ofNullable(norma.getEnlaceRegimenLegal()));
  }

  /**
   * La categoría de una regla según el glosario. El {@code switch} es exhaustivo sobre los datos:
   * si se agrega una clase de datos, no compila hasta decidir su categoría.
   */
  static String categoria(DatosDeRegla datos) {
    return switch (datos) {
      case DatosDeRegla.DePrograma d -> COMPONENTES_Y_CREDITOS;
      case DatosDeRegla.DeComponente d ->
          d.componente() instanceof ComponenteDeLibreEleccion
              ? LIBRE_ELECCION
              : COMPONENTES_Y_CREDITOS;
      case DatosDeRegla.DeMateria d -> MATERIAS;
      case DatosDeRegla.DeAgrupacion d -> AGRUPACIONES;
      case DatosDeRegla.DePrerrequisito d -> PRERREQUISITOS_Y_HABILITACION;
      case DatosDeRegla.DeCorrequisito d -> PRERREQUISITOS_Y_HABILITACION;
      case DatosDeRegla.DeHabilitacion d -> PRERREQUISITOS_Y_HABILITACION;
      case DatosDeRegla.DeEquivalencia d -> EQUIVALENCIAS;
      case DatosDeRegla.DeCargaPorPeriodo d -> CARGA_POR_PERIODO;
      case DatosDeRegla.DeRequisitoDeGrado d -> REQUISITOS_DE_GRADO;
      case DatosDeRegla.DeOtraCategoria d -> OTRA;
    };
  }

  private static ProgramaVista aVista(ProgramaEntity programa) {
    return new ProgramaVista(
        new ProgramaId(programa.getId()),
        programa.getNombre(),
        programa.getCodigoSia(),
        programa.getFacultad());
  }
}
