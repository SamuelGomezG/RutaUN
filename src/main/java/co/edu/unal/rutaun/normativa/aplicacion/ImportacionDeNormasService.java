package co.edu.unal.rutaun.normativa.aplicacion;

import co.edu.unal.rutaun.compartido.CodigoMateria;
import co.edu.unal.rutaun.compartido.EstadoRegla;
import co.edu.unal.rutaun.compartido.Momento;
import co.edu.unal.rutaun.compartido.NormaId;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.normativa.dominio.Afectacion;
import co.edu.unal.rutaun.normativa.dominio.Alcance;
import co.edu.unal.rutaun.normativa.dominio.ConsolidadoValidado;
import co.edu.unal.rutaun.normativa.dominio.DatosDeRegla;
import co.edu.unal.rutaun.normativa.dominio.Fuente;
import co.edu.unal.rutaun.normativa.dominio.Materia;
import co.edu.unal.rutaun.normativa.dominio.MotivoDeVersion;
import co.edu.unal.rutaun.normativa.dominio.Norma;
import co.edu.unal.rutaun.normativa.dominio.Regla;
import co.edu.unal.rutaun.normativa.dominio.ReglaEnVersion;
import co.edu.unal.rutaun.normativa.dominio.RevisionDelCatalogo;
import co.edu.unal.rutaun.normativa.dominio.Validacion;
import co.edu.unal.rutaun.normativa.dominio.ValidadorDelConsolidado;
import co.edu.unal.rutaun.normativa.dominio.VersionDelConsolidado;
import co.edu.unal.rutaun.normativa.dominio.Vigencia;
import co.edu.unal.rutaun.normativa.persistencia.MateriaRepository;
import co.edu.unal.rutaun.normativa.persistencia.NormaEntity;
import co.edu.unal.rutaun.normativa.persistencia.NormaRepository;
import co.edu.unal.rutaun.normativa.persistencia.ProgramaEntity;
import co.edu.unal.rutaun.normativa.persistencia.ProgramaRepository;
import co.edu.unal.rutaun.normativa.persistencia.ReglaEnVersionEntity;
import co.edu.unal.rutaun.normativa.persistencia.ReglaEnVersionRepository;
import co.edu.unal.rutaun.normativa.persistencia.ReglaEntity;
import co.edu.unal.rutaun.normativa.persistencia.VersionDelConsolidadoRepository;
import co.edu.unal.rutaun.normativa.persistencia.VersionEntity;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import java.io.InputStream;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirma una incorporación leída de un archivo JSON: guarda la norma y sus reglas, y crea una
 * versión nueva del consolidado por cada programa del alcance. La operación es atómica por archivo.
 *
 * <p>También registra en el catálogo global las materias nuevas de las reglas de materia y rechaza
 * la incorporación si una materia llega con otros créditos (UC07 ext. 6d).
 *
 * <p>UC07-HU03-T4 (#96, #130). La norma ya registrada por su identificación se omite, sin validar
 * sus reglas (UC07 paso 4). Los programas se resuelven contra los ya cargados por SOP-03; no se
 * generan identificadores de programa. Antes de guardar, {@link ValidadorDelConsolidado} valida las
 * reglas nuevas en cada programa del alcance y arma la versión resultante con las reglas de la
 * anterior, con el estado que tenían en ella, más las de la norma incorporada; las afectaciones
 * todavía no se aplican al armar la versión (#175). El resultado informa si ningún plan queda
 * desactualizado (UC07 ext. 5a, #135).
 */
@Service
public class ImportacionDeNormasService {

  private static final String ADMINISTRADOR_DE_SEMILLA = "Semilla de desarrollo";

  private final ProgramaRepository programas;
  private final NormaRepository normas;
  private final MateriaRepository materias;
  private final VersionDelConsolidadoRepository versiones;
  private final ReglaEnVersionRepository reglasEnVersion;
  private final Clock reloj;

  /** Crea el servicio con los repositorios y el reloj de la aplicación. */
  public ImportacionDeNormasService(
      ProgramaRepository programas,
      NormaRepository normas,
      MateriaRepository materias,
      VersionDelConsolidadoRepository versiones,
      ReglaEnVersionRepository reglasEnVersion,
      Clock reloj) {
    this.programas = ArgumentChecks.obligatorio(programas, "programas");
    this.normas = ArgumentChecks.obligatorio(normas, "normas");
    this.materias = ArgumentChecks.obligatorio(materias, "materias");
    this.versiones = ArgumentChecks.obligatorio(versiones, "versiones");
    this.reglasEnVersion = ArgumentChecks.obligatorio(reglasEnVersion, "reglasEnVersion");
    this.reloj = ArgumentChecks.obligatorio(reloj, "reloj");
  }

  /**
   * Importa una norma desde JSON.
   *
   * @param entrada contenido del archivo
   * @return si se creó la norma, cuántas versiones se crearon y si ningún plan queda desactualizado
   *     por ella
   * @throws ArchivoDeNormativaInvalidoException si el JSON o las reglas no pasan la validación
   */
  @Transactional
  public ResultadoDeImportacionDeNormas importar(InputStream entrada) {
    IncorporacionJsonReader.ResultadoDeLectura lectura = IncorporacionJsonReader.leer(entrada);
    boolean normaYaRegistrada = normaYaRegistrada(lectura);
    var valida =
        switch (exigirReglasAfectadasRegistradas(lectura, normaYaRegistrada)) {
          case ValidadorDeIncorporacion.ResultadoDeValidacion.Invalida invalida ->
              throw new ArchivoDeNormativaInvalidoException(String.join(" ", invalida.motivos()));
          case ValidadorDeIncorporacion.ResultadoDeValidacion.ReglaAfectadaNoRegistrada
                  noRegistrada ->
              throw new ArchivoDeNormativaInvalidoException(
                  "La regla \""
                      + noRegistrada.objeto()
                      + "\" ("
                      + noRegistrada.articulo()
                      + ") afecta una regla que no está registrada.");
          case ValidadorDeIncorporacion.ResultadoDeValidacion.Valida v -> v;
        };
    IncorporacionLeida incorporacion = valida.incorporacion();
    NormaLeida normaLeida = incorporacion.norma();
    String identificacion = identificacion(normaLeida);
    if (normaYaRegistrada) {
      return new ResultadoDeImportacionDeNormas(false, identificacion, 0, false);
    }

    Alcance alcance = alcance(normaLeida.alcance());
    final Norma norma =
        Norma.reconstituir(
            normaLeida.id(),
            normaLeida.identificacion(),
            normaLeida.tipoDeEfecto(),
            normaLeida.fechaExpedicion(),
            normaLeida.vigencia(),
            normaLeida.enlaceRegimenLegal(),
            alcance);
    List<ProgramaEntity> programasDelAlcance = programasDelAlcance(normaLeida.alcance());
    if (programasDelAlcance.isEmpty()) {
      throw new ArchivoDeNormativaInvalidoException(
          "La norma no comprende ningún programa cargado.");
    }

    LocalDate fecha = LocalDate.now(reloj);
    exigirQueElEstadoSePuedaCalcular(normaLeida, incorporacion.reglas(), fecha);
    exigirQueLasNormasAfectadasExistan(normaLeida, incorporacion.reglas());
    List<Materia> materiasNuevas = materiasNuevas(incorporacion.reglas());
    List<VersionPorCrear> porCrear =
        validarEnCadaPrograma(
            programasDelAlcance,
            normaLeida.vigencia(),
            conSuEstado(incorporacion.reglas(), normaLeida, fecha));
    guardar(norma, incorporacion.reglas(), materiasNuevas);

    MotivoDeVersion motivo =
        new MotivoDeVersion.PorIncorporacion(norma.id(), ADMINISTRADOR_DE_SEMILLA);
    int creadas = 0;
    for (VersionPorCrear version : porCrear) {
      crearVersion(version, motivo, fecha);
      creadas++;
    }
    return new ResultadoDeImportacionDeNormas(
        true, identificacion, creadas, valida.ningunPlanQuedaDesactualizado());
  }

  private List<Materia> materiasNuevas(List<Regla> reglasDeLaNorma) {
    List<CodigoMateria> codigos =
        reglasDeLaNorma.stream()
            .filter(regla -> regla.datos() instanceof DatosDeRegla.DeMateria)
            .map(regla -> ((DatosDeRegla.DeMateria) regla.datos()).materia().codigo())
            .distinct()
            .toList();
    List<Materia> catalogo =
        materias.findAllById(codigos.stream().map(CodigoMateria::valor).toList()).stream()
            .map(MateriaMapper::aDominio)
            .toList();
    RevisionDelCatalogo revision = RevisionDelCatalogo.de(reglasDeLaNorma, catalogo);
    if (!revision.motivos().isEmpty()) {
      throw new ArchivoDeNormativaInvalidoException(String.join(" ", revision.motivos()));
    }
    return revision.nuevas();
  }

  private void guardar(Norma norma, List<Regla> reglasDeLaNorma, List<Materia> materiasNuevas) {
    materias.saveAll(materiasNuevas.stream().map(MateriaMapper::aEntidad).toList());
    normas.save(NormaMapper.aEntidad(norma, reglasDeLaNorma));
  }

  /**
   * Mientras #147 no calcule el estado por periodo, rechaza una vigencia cuyo estado no se puede
   * decidir con las comparaciones de fechas de hoy.
   */
  private static void exigirQueElEstadoSePuedaCalcular(
      NormaLeida norma, List<Regla> reglas, LocalDate hoy) {
    exigirVigenciaConEstado(norma.vigencia(), "la norma " + identificacion(norma), hoy);
    for (Regla regla : reglas) {
      regla
          .vigenciaPropia()
          .ifPresent(
              vigencia ->
                  exigirVigenciaConEstado(vigencia, "la regla \"" + regla.objeto() + "\"", hoy));
    }
  }

  private static void exigirVigenciaConEstado(Vigencia vigencia, String ambito, LocalDate hoy) {
    if (vigencia.aplicaDesde() instanceof Momento.EnPeriodo periodo
        && periodo.periodo().anio() >= hoy.getYear()) {
      throw new ArchivoDeNormativaInvalidoException(
          "La vigencia de "
              + ambito
              + " usa un periodo cuyo estado todavía no se puede calcular: solo se admite un"
              + " periodo de inicio de un año anterior.");
    }
    if (vigencia.vigenteHasta().orElse(null) instanceof Momento.EnPeriodo) {
      throw new ArchivoDeNormativaInvalidoException(
          "La vigencia de "
              + ambito
              + " usa un periodo cuyo estado todavía no se puede calcular: la «vigencia hasta»"
              + " por periodo llega con #147.");
    }
  }

  /**
   * La llave {@code norma_afectada_id} exige una norma real. Mientras #182 no resuelva la norma
   * citada, solo se admite el artículo de la misma norma: para otra, el lector calcula su id a
   * partir de la identificación y no coincide con el UUID con que se guardó la norma importada.
   */
  private void exigirQueLasNormasAfectadasExistan(NormaLeida norma, List<Regla> reglas) {
    for (Regla regla : reglas) {
      Optional<Fuente> articulo = regla.afectacion().flatMap(Afectacion::articuloAfectado);
      if (articulo.isEmpty()) {
        continue;
      }
      UUID normaAfectada = articulo.get().norma().valor();
      if (!normaAfectada.equals(norma.id().valor()) && normas.findById(normaAfectada).isEmpty()) {
        throw new ArchivoDeNormativaInvalidoException(
            "La regla \""
                + regla.objeto()
                + "\" ("
                + regla.fuente().articulo()
                + ") afecta un artículo de una norma que no se pudo resolver.");
      }
    }
  }

  /**
   * Valida la incorporación y exige que toda regla afectada por otra ya esté registrada, salvo que
   * la norma ya estuviera registrada (UC07 ext. 4c): en ese caso la carga se omite sin revalidar
   * las reglas del archivo.
   *
   * <p>UC07 ext. 6b. Mientras el lector no resuelva la regla real (#182), deriva el identificador
   * de la regla afectada de su norma, su artículo y su objeto, y ese identificador no coincide con
   * una regla guardada; por eso toda afectación de destino {@code REGLA} produce {@link
   * ValidadorDeIncorporacion.ResultadoDeValidacion.ReglaAfectadaNoRegistrada}.
   */
  private ValidadorDeIncorporacion.ResultadoDeValidacion exigirReglasAfectadasRegistradas(
      IncorporacionJsonReader.ResultadoDeLectura lectura, boolean normaYaRegistrada) {
    return ValidadorDeIncorporacion.validar(
        lectura, normaYaRegistrada ? id -> true : id -> normas.existsByReglasId(id.valor()));
  }

  /** Dice si la lectura identifica una norma ya registrada por su tipo, número, año y órgano. */
  private boolean normaYaRegistrada(IncorporacionJsonReader.ResultadoDeLectura lectura) {
    if (!(lectura instanceof IncorporacionJsonReader.ResultadoDeLectura.Leida leida)) {
      return false;
    }
    NormaLeida norma = leida.incorporacion().norma();
    return normas
        .findByTipoAndNumeroAndAnioAndOrganoClave(
            norma.identificacion().tipo().name(),
            norma.identificacion().numero(),
            norma.identificacion().anio(),
            norma.identificacion().organo().clave())
        .isPresent();
  }

  private static List<ReglaEnVersion> conSuEstado(
      List<Regla> reglas, NormaLeida norma, LocalDate hoy) {
    return reglas.stream()
        .map(regla -> new ReglaEnVersion(regla, estadoDe(regla, norma, hoy)))
        .toList();
  }

  private static EstadoRegla estadoDe(Regla regla, NormaLeida norma, LocalDate hoy) {
    Vigencia vigencia = regla.vigenciaPropia().orElse(norma.vigencia());
    if (vigencia.vigenteHasta().orElse(null) instanceof Momento.EnFecha hasta
        && hasta.fecha().isBefore(hoy)) {
      return EstadoRegla.YA_NO_RIGE;
    }
    if (vigencia.aplicaDesde() instanceof Momento.EnFecha desde && desde.fecha().isAfter(hoy)) {
      return EstadoRegla.PROGRAMADA;
    }
    return EstadoRegla.VIGENTE;
  }

  private Alcance alcance(AlcanceLeida leida) {
    return new Alcance(
        leida.tipo(),
        leida.facultades(),
        idsDeProgramas(leida.programas()),
        idsDeProgramas(leida.exclusiones()),
        leida.texto());
  }

  private Set<ProgramaId> idsDeProgramas(Set<String> codigos) {
    return codigos.stream()
        .map(this::programaPorCodigo)
        .map(ProgramaEntity::getId)
        .map(ProgramaId::new)
        .collect(Collectors.toSet());
  }

  private List<ProgramaEntity> programasDelAlcance(AlcanceLeida alcance) {
    Set<String> exclusiones = new HashSet<>(alcance.exclusiones());
    List<ProgramaEntity> candidatos =
        switch (alcance.tipo()) {
          case TODOS -> programas.findAll();
          case FACULTADES ->
              programas.findAll().stream()
                  .filter(
                      programa ->
                          alcance.facultades().stream()
                              .anyMatch(
                                  facultad ->
                                      facultad.codigo().equals(programa.getFacultadCodigo())))
                  .toList();
          case PROGRAMAS ->
              alcance.programas().stream().map(this::programaPorCodigo).distinct().toList();
        };
    return candidatos.stream()
        .filter(programa -> !exclusiones.contains(programa.getCodigoSia()))
        .toList();
  }

  private ProgramaEntity programaPorCodigo(String codigo) {
    return programas
        .findByCodigoSia(codigo)
        .orElseThrow(
            () ->
                new ArchivoDeNormativaInvalidoException(
                    "No hay un programa cargado con el código SIA " + codigo + "."));
  }

  private List<VersionPorCrear> validarEnCadaPrograma(
      List<ProgramaEntity> programasDelAlcance, Vigencia vigencia, List<ReglaEnVersion> nuevas) {
    List<VersionPorCrear> porCrear = new ArrayList<>(programasDelAlcance.size());
    Set<String> motivos = new LinkedHashSet<>();
    for (ProgramaEntity programa : programasDelAlcance) {
      Optional<VersionDelConsolidado> anterior =
          versiones.findTopByProgramaIdOrderByNumeroDesc(programa.getId()).map(this::cargarVersion);
      switch (ValidadorDelConsolidado.validar(
          new ProgramaId(programa.getId()), anterior, vigencia, nuevas)) {
        case Validacion.Valido valido ->
            porCrear.add(new VersionPorCrear(anterior, valido.consolidado()));
        case Validacion.Invalido invalido -> motivos.addAll(invalido.motivos());
      }
    }
    if (!motivos.isEmpty()) {
      throw new ArchivoDeNormativaInvalidoException(String.join(" ", motivos));
    }
    return porCrear;
  }

  private void crearVersion(VersionPorCrear porCrear, MotivoDeVersion motivo, LocalDate fecha) {
    ConsolidadoValidado validado = porCrear.validado();
    VersionDelConsolidado version =
        porCrear
            .anterior()
            .map(v -> v.siguiente(validado, motivo, fecha))
            .orElseGet(() -> VersionDelConsolidado.primera(validado, motivo, fecha));
    VersionDelConsolidadoMapper.Filas filas = VersionDelConsolidadoMapper.aEntidades(version);
    versiones.save(filas.version());
    reglasEnVersion.saveAll(filas.reglasEnVersion());
  }

  private record VersionPorCrear(
      Optional<VersionDelConsolidado> anterior, ConsolidadoValidado validado) {}

  private VersionDelConsolidado cargarVersion(VersionEntity entidad) {
    List<ReglaEnVersionEntity> filas = reglasEnVersion.findByVersionId(entidad.getId());
    List<UUID> ids = filas.stream().map(ReglaEnVersionEntity::getReglaId).toList();
    Map<UUID, Regla> reglasPorId = new HashMap<>();
    for (NormaEntity norma : normas.findDeLasReglas(ids)) {
      NormaId normaId = new NormaId(norma.getId());
      for (ReglaEntity regla : norma.getReglas()) {
        reglasPorId.put(regla.getId(), ReglaMapper.aDominio(regla, normaId));
      }
    }
    return VersionDelConsolidadoMapper.aDominio(entidad, filas, reglasPorId);
  }

  private static String identificacion(NormaLeida norma) {
    return norma.identificacion().tipo()
        + " "
        + norma.identificacion().numero()
        + " de "
        + norma.identificacion().anio()
        + ", "
        + norma.identificacion().organo().nombre();
  }
}
