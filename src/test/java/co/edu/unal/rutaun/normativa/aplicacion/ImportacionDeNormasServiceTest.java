package co.edu.unal.rutaun.normativa.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.edu.unal.rutaun.compartido.EstadoRegla;
import co.edu.unal.rutaun.normativa.persistencia.ColumnasDeMomento;
import co.edu.unal.rutaun.normativa.persistencia.MateriaRepository;
import co.edu.unal.rutaun.normativa.persistencia.NormaEntity;
import co.edu.unal.rutaun.normativa.persistencia.NormaRepository;
import co.edu.unal.rutaun.normativa.persistencia.ProgramaRepository;
import co.edu.unal.rutaun.normativa.persistencia.ReglaEnVersionEntity;
import co.edu.unal.rutaun.normativa.persistencia.ReglaEntity;
import co.edu.unal.rutaun.normativa.persistencia.VersionDelConsolidadoRepository;
import co.edu.unal.rutaun.normativa.persistencia.VersionEntity;
import co.edu.unal.rutaun.soporte.PruebaDeIntegracion;
import jakarta.persistence.EntityManager;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.annotation.Transactional;

/**
 * UC07-HU03-T4 (#96): carga real de la semilla mínima de normas. Los casos de acumulación entre
 * versiones cubren el defecto #130.
 */
@PruebaDeIntegracion
@Transactional
class ImportacionDeNormasServiceTest {

  private static final String FECHA = "{ \"tipo\": \"FECHA\", \"fecha\": \"2026-01-15\" }";

  private final ImportacionDeProgramasService programas;
  private final ImportacionDeNormasService normas;
  private final NormaRepository normasGuardadas;
  private final MateriaRepository materiasGuardadas;
  private final VersionDelConsolidadoRepository versiones;
  private final ProgramaRepository programasGuardados;
  private final Clock reloj;

  @Autowired private EntityManager em;

  @Autowired
  ImportacionDeNormasServiceTest(
      ImportacionDeProgramasService programas,
      ImportacionDeNormasService normas,
      NormaRepository normasGuardadas,
      MateriaRepository materiasGuardadas,
      VersionDelConsolidadoRepository versiones,
      ProgramaRepository programasGuardados,
      Clock reloj) {
    this.programas = programas;
    this.normas = normas;
    this.normasGuardadas = normasGuardadas;
    this.materiasGuardadas = materiasGuardadas;
    this.versiones = versiones;
    this.programasGuardados = programasGuardados;
    this.reloj = reloj;
  }

  @Test
  void uc07_hu03_t4_unaIncorporacionValidaGuardaNormaReglasYVersion() throws IOException {
    cargarProgramas();

    ResultadoDeImportacionDeNormas resultado = importarNorma();

    assertThat(resultado.creada()).isTrue();
    assertThat(resultado.versionesCreadas()).isEqualTo(1);
    assertThat(normasTodas()).hasSize(1);
    assertThat(programasGuardados.findByCodigoSia("2879")).isPresent();
    assertThat(reglaCuenta()).isEqualTo(20);
    assertThat(versionesTodas()).hasSize(1);
    assertThat(todasLasReglasEnVersion()).hasSize(20);
    assertThat(todasLasReglasEnVersion())
        .extracting(ReglaEnVersionEntity::getEstado)
        .containsOnly("VIGENTE");
    assertThat(versionesTodas().get(0).getNumero()).isEqualTo(1);
  }

  @Test
  void uc07_ext6b_importarUnaAfectacionAUnaReglaNoRegistradaSeRechaza() throws IOException {
    cargarProgramas();

    assertThatThrownBy(() -> importarNorma("json/invalidos/afecta-regla-no-registrada.json"))
        .isInstanceOf(ArchivoDeNormativaInvalidoException.class)
        .hasMessageContaining("no está registrada");

    assertThat(normasTodas()).isEmpty();
    assertThat(reglaCuenta()).isZero();
    assertThat(versionesTodas()).isEmpty();
  }

  @Test
  void uc07_hu03_t4_repetirLaCargaOmiteLaNormaYNoDuplicaVersiones() throws IOException {
    cargarProgramas();
    importarNorma();
    long normasAntes = normaCuenta();
    long versionesAntes = versionCuenta();

    ResultadoDeImportacionDeNormas segunda = importarNorma();

    assertThat(segunda.creada()).isFalse();
    assertThat(segunda.versionesCreadas()).isZero();
    assertThat(normaCuenta()).isEqualTo(normasAntes);
    assertThat(versionCuenta()).isEqualTo(versionesAntes);
  }

  @Test
  void uc07_ext4c_unaNormaYaRegistradaConDestinoReglaSeOmite() throws IOException {
    cargarProgramas();
    importarNorma("semilla/acuerdo-003a-2022.json");
    long normasAntes = normasGuardadas.count();
    long reglasAntes = reglaCuenta();
    long versionesAntes = versiones.count();
    String json =
        leer("json/invalidos/afecta-regla-no-registrada.json")
            .replace("\"numero\": \"994\"", "\"numero\": \"003-A\"")
            .replace("\"anio\": 2026", "\"anio\": 2022")
            .replace(
                "\"organo\": { \"nombre\": \"Consejo de Facultad de Ingeniería (datos de prueba)\","
                    + " \"nivel\": \"FACULTAD\", \"facultad\": \"ING\" }",
                "\"organo\": { \"nombre\": \"Consejo Académico\", \"nivel\": \"NACIONAL\","
                    + " \"facultad\": null }");

    ResultadoDeImportacionDeNormas resultado = importarTexto(json);

    assertThat(resultado.creada()).isFalse();
    assertThat(resultado.versionesCreadas()).isZero();
    assertThat(normasGuardadas.count()).isEqualTo(normasAntes);
    assertThat(reglaCuenta()).isEqualTo(reglasAntes);
    assertThat(versiones.count()).isEqualTo(versionesAntes);
  }

  @Test
  void uc07_hu03_t4_laVersionNuevaConservaLasReglasDeLaAnterior() throws IOException {
    cargarProgramas();
    importarNorma("semilla/acuerdo-003a-2022.json");

    VersionEntity primera = versionesOrdenadas().get(0);
    ReglaEnVersionEntity heredada = primera.getReglasEnVersion().get(0);
    // Una versión no se modifica por el dominio: el estado se fija con un UPDATE.
    em.flush();
    em.createQuery("UPDATE ReglaEnVersionEntity r SET r.estado = :estado WHERE r.id = :id")
        .setParameter("estado", EstadoRegla.YA_NO_RIGE.name())
        .setParameter("id", heredada.getId())
        .executeUpdate();
    em.clear();

    importarNorma("semilla/acuerdo-008-2008.json");

    List<VersionEntity> ordenadas = versionesOrdenadas();

    assertThat(ordenadas).extracting(VersionEntity::getNumero).containsExactly(1, 2);
    assertThat(reglasPorVersion()).containsEntry(1, 20).containsEntry(2, 27);
    assertThat(idsDeReglas(ordenadas.get(1))).containsAll(idsDeReglas(ordenadas.get(0)));
    Map<UUID, String> estadosDeLaPrimera = estadosPorRegla(ordenadas.get(0));
    Map<UUID, String> estadosDeLaSegunda = estadosPorRegla(ordenadas.get(1));
    estadosDeLaPrimera.forEach(
        (id, estado) -> assertThat(estadosDeLaSegunda).containsEntry(id, estado));
    assertThat(estadosDeLaSegunda)
        .as("el estado heredado se copia, no se recalcula")
        .containsEntry(heredada.getReglaId(), EstadoRegla.YA_NO_RIGE.name());
    assertThat(ordenadas).extracting(VersionEntity::getNumeroPlanDeEstudios).containsExactly(1, 1);
  }

  @Test
  void uc07_hu03_t4_unaNormaVencidaDejaSusReglasEnYaNoRige() throws IOException {
    cargarProgramas();

    importarNorma("json/validos/norma-vencida.json");

    assertThat(todasLasReglasEnVersion())
        .as("las reglas de una norma vencida quedan en YA_NO_RIGE")
        .isNotEmpty()
        .extracting(ReglaEnVersionEntity::getEstado)
        .containsOnly(EstadoRegla.YA_NO_RIGE.name());
  }

  @Test
  void uc07_ext5a_unaNormaConTodasSusReglasInformativasLoInforma() throws IOException {
    cargarProgramas();
    importarNorma("semilla/acuerdo-003a-2022.json");

    ResultadoDeImportacionDeNormas resultado =
        importarNorma("json/validos/norma-toda-informativa.json");

    assertThat(resultado.creada()).isTrue();
    assertThat(resultado.versionesCreadas()).isEqualTo(1);
    assertThat(resultado.ningunPlanQuedaDesactualizado()).isTrue();
    assertThat(normaCuenta()).isEqualTo(2);
    assertThat(versionCuenta()).isEqualTo(2);
    assertThat(reglasPorVersion()).containsEntry(2, 22);
  }

  @Test
  void uc07_ext5a_unaNormaConReglasDelPlanNoLoInforma() throws IOException {
    cargarProgramas();

    ResultadoDeImportacionDeNormas resultado = importarNorma("semilla/acuerdo-003a-2022.json");

    assertThat(resultado.creada()).isTrue();
    assertThat(resultado.ningunPlanQuedaDesactualizado()).isFalse();
  }

  @Test
  void uc07_ext5a_laNormaYaCargadaNoLoInforma() throws IOException {
    cargarProgramas();
    ResultadoDeImportacionDeNormas primera =
        importarNorma("json/validos/norma-toda-informativa.json");

    ResultadoDeImportacionDeNormas segunda =
        importarNorma("json/validos/norma-toda-informativa.json");

    assertThat(primera.ningunPlanQuedaDesactualizado()).isTrue();
    assertThat(segunda.creada()).isFalse();
    assertThat(segunda.versionesCreadas()).isZero();
    assertThat(segunda.ningunPlanQuedaDesactualizado()).isFalse();
  }

  @Test
  void uc07_hu03_t4_laVersionVigenteTieneLasReglasDeLasTresNormas() throws IOException {
    cargarProgramas();
    importarNorma("semilla/acuerdo-003a-2022.json");
    importarNorma("semilla/acuerdo-008-2008.json");
    importarNorma("semilla/acuerdo-11-2023.json");

    List<VersionEntity> ordenadas = versionesOrdenadas();

    assertThat(normaCuenta()).isEqualTo(3);
    assertThat(reglaCuenta()).isEqualTo(276);
    assertThat(ordenadas).hasSize(3);
    assertThat(reglasPorVersion()).containsEntry(1, 20).containsEntry(2, 27).containsEntry(3, 276);
    assertThat(ordenadas)
        .extracting(VersionEntity::getNumeroPlanDeEstudios)
        .containsExactly(1, 1, 2);
    assertThat(
            versiones.findTopByProgramaIdOrderByNumeroDesc(
                programasGuardados.findByCodigoSia("2879").orElseThrow().getId()))
        .hasValueSatisfying(vigente -> assertThat(vigente.getNumero()).isEqualTo(3));

    Set<UUID> normasDeLaVigente =
        normasGuardadas.findDeLasReglas(idsDeReglas(ordenadas.get(2))).stream()
            .map(NormaEntity::getId)
            .collect(Collectors.toSet());
    assertThat(normasDeLaVigente).hasSize(3);
  }

  @Test
  void tt04_laImportacionRegistraLasMateriasEnElCatalogo() throws IOException {
    cargarProgramas();

    importarNorma("semilla/acuerdo-11-2023.json");

    assertThat(materiasGuardadas.count()).isEqualTo(105);
    assertThat(materiasGuardadas.findById("2016699"))
        .hasValueSatisfying(materia -> assertThat(materia.getCreditos()).isEqualTo(3));
  }

  @Test
  void uc07_ext6d_unaMateriaConOtrosCreditosRechazaLaIncorporacion() throws IOException {
    cargarProgramas();
    importarNorma("semilla/acuerdo-11-2023.json");
    long normasAntes = normasGuardadas.count();

    assertThatThrownBy(() -> importarNorma("json/invalidos/materia-con-otros-creditos.json"))
        .isInstanceOf(ArchivoDeNormativaInvalidoException.class)
        .hasMessageContaining("2016699")
        .hasMessageContaining("le da 4")
        .hasMessageContaining("tiene 3");

    assertThat(normasGuardadas.count()).isEqualTo(normasAntes);
    assertThat(materiasGuardadas.findById("2016699"))
        .hasValueSatisfying(materia -> assertThat(materia.getCreditos()).isEqualTo(3));
    assertThat(materiasGuardadas.findById("9000099")).isEmpty();
  }

  @Test
  void tt04_otraNormaConLosMismosCreditosNoDuplicaElCatalogo() throws IOException {
    cargarProgramas();
    importarNorma("semilla/acuerdo-11-2023.json");
    String conLosMismosCreditos =
        leer("json/invalidos/materia-con-otros-creditos.json")
            .replace("\"creditos\": 4", "\"creditos\": 3");

    ResultadoDeImportacionDeNormas resultado = importarTexto(conLosMismosCreditos);

    assertThat(resultado.creada()).isTrue();
    assertThat(materiasGuardadas.count()).isEqualTo(106);
  }

  @Test
  void uc07_ext6d_dosCreditosEnLaMismaNormaNoGuardanNada() throws IOException {
    cargarProgramas();
    String conDosCreditos =
        Pattern.compile("(?<creditos>\"codigo\"\\s*:\\s*\"2028837\"[^}]*?\"creditos\"\\s*:\\s*)4")
            .matcher(leer("semilla/acuerdo-11-2023.json"))
            .replaceFirst("${creditos}5");

    assertThatThrownBy(() -> importarTexto(conDosCreditos))
        .isInstanceOf(ArchivoDeNormativaInvalidoException.class)
        .hasMessageContaining("2028837")
        .hasMessageContaining("en esta norma");

    assertThat(materiasGuardadas.count()).isZero();
  }

  @Test
  void uc07_paso6_unaNormaConUnPeriodoDeUnAnioAnteriorQuedaVigente() throws IOException {
    cargarProgramas();

    ResultadoDeImportacionDeNormas resultado =
        importarTexto(normaCon(periodo("2020-1"), "null", "null"));

    assertThat(resultado.creada()).isTrue();
    assertThat(todasLasReglasEnVersion())
        .extracting(ReglaEnVersionEntity::getEstado)
        .containsOnly(EstadoRegla.VIGENTE.name());
    NormaEntity guardada = normasGuardadas.findAll().getFirst();
    assertThat(guardada.getAplicaDesde())
        .isEqualTo(new ColumnasDeMomento("PERIODO", null, "2020-1"));
  }

  @ParameterizedTest
  @EnumSource(CasoDePeriodo.class)
  void tt04_unPeriodoCuyoEstadoNoSePuedeCalcularSeRechaza(CasoDePeriodo caso) throws IOException {
    cargarProgramas();
    int anio = LocalDate.now(reloj).getYear();
    String esteAnio = periodo(anio + "-1");
    String anioSiguiente = periodo((anio + 1) + "-1");

    String json =
        switch (caso) {
          case INICIO_DEL_ANIO -> normaCon(esteAnio, "null", "null");
          case INICIO_FUTURO -> normaCon(anioSiguiente, "null", "null");
          case HASTA_POR_PERIODO -> normaCon(FECHA, esteAnio, "null");
          case VIGENCIA_PROPIA_DESDE -> normaCon(FECHA, "null", vigenciaPropia(esteAnio, "null"));
          case VIGENCIA_PROPIA_HASTA -> normaCon(FECHA, "null", vigenciaPropia(FECHA, esteAnio));
        };

    assertThatThrownBy(() -> importarTexto(json))
        .isInstanceOf(ArchivoDeNormativaInvalidoException.class)
        .hasMessageContaining("periodo");

    assertThat(normasGuardadas.count()).isZero();
    assertThat(reglaCuenta()).isZero();
  }

  private String leer(String archivo) throws IOException {
    try (InputStream entrada = new ClassPathResource(archivo).getInputStream()) {
      return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  @Test
  void uc07_ext6b_unaAfectacionAUnArticuloDeOtraNormaSeRechaza() throws IOException {
    cargarProgramas();
    importarNorma("semilla/acuerdo-003a-2022.json");

    assertThatThrownBy(() -> importarTexto(afectacionAUnArticuloDelAcuerdo003A()))
        .isInstanceOf(ArchivoDeNormativaInvalidoException.class)
        .hasMessageContaining("Afecta un artículo de otra norma")
        .hasMessageContaining("art. 1");

    assertThat(normasGuardadas.count()).isEqualTo(1);
  }

  @Test
  void uc07_paso5_unaAfectacionAUnArticuloDeLaMismaNormaSeImporta() throws IOException {
    cargarProgramas();

    ResultadoDeImportacionDeNormas resultado = importarTexto(afectacionAUnArticuloDeLaMismaNorma());

    assertThat(resultado.creada()).isTrue();
    NormaEntity guardada = normasGuardadas.findAll().getFirst();
    List<ReglaEntity> reglasGuardadas =
        normasGuardadas.findAll().stream().flatMap(norma -> norma.getReglas().stream()).toList();
    assertThat(reglasGuardadas).hasSize(1);
    assertThat(reglasGuardadas.getFirst().getNormaAfectadaId()).isEqualTo(guardada.getId());
  }

  private ResultadoDeImportacionDeNormas importarTexto(String json) {
    return normas.importar(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
  }

  private static String periodo(String texto) {
    return "{ \"tipo\": \"PERIODO\", \"periodo\": \"" + texto + "\" }";
  }

  private static String vigenciaPropia(String aplicaDesde, String vigenteHasta) {
    return "{ \"aplicaDesde\": " + aplicaDesde + ", \"vigenteHasta\": " + vigenteHasta + " }";
  }

  private static String normaCon(String aplicaDesde, String vigenteHasta, String vigenciaPropia) {
    String json =
        """
        {
          "schemaVersion": "1.0",
          "programa": {
            "codigoSia": "2879",
            "nombre": "Ingeniería de Sistemas y Computación",
            "facultad": "Ingeniería",
            "codigoFacultad": "ING"
          },
          "norma": {
            "tipo": "CIRCULAR",
            "numero": "98",
            "anio": 2026,
            "organo": { "nombre": "Vicerrectoría Académica (datos de prueba)", "nivel": "SEDE", "facultad": null },
            "tipoDeEfecto": "BASE",
            "fechaExpedicion": "2026-01-15",
            "vigencia": {
              "aplicaDesde": %s,
              "vigenteHasta": %s
            },
            "enlaceRegimenLegal": null,
            "alcance": {
              "tipo": "PROGRAMAS",
              "facultades": [],
              "programas": ["2879"],
              "exclusiones": [],
              "texto": "Norma ficticia de prueba (datos de prueba)."
            }
          },
          "reglas": [
            {
              "categoria": "OTRA",
              "objeto": "Regla ficticia (datos de prueba)",
              "enunciado": "Regla ficticia para probar la guarda de periodos (datos de prueba).",
              "articulo": "art. 1",
              "vigenciaPropia": %s,
              "clasificacion": "INFORMATIVA",
              "afectacion": null,
              "datos": { "tipo": "OTRA" }
            }
          ]
        }
        """;
    return json.formatted(aplicaDesde, vigenteHasta, vigenciaPropia);
  }

  private static String afectacionAUnArticuloDelAcuerdo003A() {
    return afectacionAUnArticulo(
        "ACUERDO",
        "003-A",
        2022,
        organoJson("Consejo Académico", "NACIONAL", null),
        "Afecta un artículo de otra norma (datos de prueba)",
        "Regla ficticia que afecta el artículo 7 del Acuerdo 003-A (datos de prueba).");
  }

  private static String afectacionAUnArticuloDeLaMismaNorma() {
    return afectacionAUnArticulo(
        "CIRCULAR",
        "98",
        2026,
        organoJson("Vicerrectoría Académica (datos de prueba)", "SEDE", null),
        "Afecta un artículo de la misma norma (datos de prueba)",
        "Regla ficticia que afecta el artículo 7 de su propia norma (datos de prueba).");
  }

  private static String afectacionAUnArticulo(
      String tipoNorma,
      String numeroNorma,
      int anioNorma,
      String organoNorma,
      String objeto,
      String enunciado) {
    String json =
        """
        {
          "schemaVersion": "1.0",
          "programa": {
            "codigoSia": "2879",
            "nombre": "Ingeniería de Sistemas y Computación",
            "facultad": "Ingeniería",
            "codigoFacultad": "ING"
          },
          "norma": {
            "tipo": "CIRCULAR",
            "numero": "98",
            "anio": 2026,
            "organo": { "nombre": "Vicerrectoría Académica (datos de prueba)", "nivel": "SEDE", "facultad": null },
            "tipoDeEfecto": "BASE",
            "fechaExpedicion": "2026-01-15",
            "vigencia": {
              "aplicaDesde": { "tipo": "FECHA", "fecha": "2026-01-15" },
              "vigenteHasta": null
            },
            "enlaceRegimenLegal": null,
            "alcance": {
              "tipo": "PROGRAMAS",
              "facultades": [],
              "programas": ["2879"],
              "exclusiones": [],
              "texto": "Norma ficticia de prueba (datos de prueba)."
            }
          },
          "reglas": [
            {
              "categoria": "OTRA",
              "objeto": "%s",
              "enunciado": "%s",
              "articulo": "art. 1",
              "vigenciaPropia": null,
              "clasificacion": "INFORMATIVA",
              "afectacion": {
                "tipo": "MODIFICA",
                "destino": {
                  "tipo": "ARTICULO",
                  "norma": {
                    "tipo": "%s",
                    "numero": "%s",
                    "anio": %d,
                    "organo": %s
                  },
                  "articulo": "art. 7"
                },
                "desde": null
              },
              "datos": { "tipo": "OTRA" }
            }
          ]
        }
        """;
    return json.formatted(objeto, enunciado, tipoNorma, numeroNorma, anioNorma, organoNorma);
  }

  private static String organoJson(String nombre, String nivel, String facultad) {
    return "{ \"nombre\": \""
        + nombre
        + "\", \"nivel\": \""
        + nivel
        + "\", \"facultad\": "
        + (facultad == null ? "null" : "\"" + facultad + "\"")
        + " }";
  }

  private enum CasoDePeriodo {
    INICIO_DEL_ANIO,
    INICIO_FUTURO,
    HASTA_POR_PERIODO,
    VIGENCIA_PROPIA_DESDE,
    VIGENCIA_PROPIA_HASTA
  }

  @Test
  void uc07_ext6f_importarUnaReglaDelPlanDeUnaNormaTemporalNoGuardaNada() throws IOException {
    cargarProgramas();

    assertThatThrownBy(() -> importarNorma("json/invalidos/norma-temporal-con-regla-del-plan.json"))
        .isInstanceOf(ArchivoDeNormativaInvalidoException.class)
        .hasMessageContaining("es temporal");

    assertThat(normasGuardadas.findAll()).isEmpty();
    assertThat(normasGuardadas.findAll().stream().flatMap(n -> n.getReglas().stream())).isEmpty();
    assertThat(versiones.findAll()).isEmpty();
  }

  @Test
  void uc07_ext6f_importarUnaReglaConVigenciaPropiaTemporalClasificadaComoDelPlanNoGuardaNada()
      throws IOException {
    cargarProgramas();

    assertThatThrownBy(() -> importarNorma("json/invalidos/temporal-del-plan.json"))
        .isInstanceOf(ArchivoDeNormativaInvalidoException.class)
        .hasMessageContaining("una regla temporal no puede ser regla del plan");

    assertThat(normasGuardadas.findAll()).isEmpty();
    assertThat(normasGuardadas.findAll().stream().flatMap(n -> n.getReglas().stream())).isEmpty();
    assertThat(versiones.findAll()).isEmpty();
  }

  @Test
  void uc07_ext4c_unaNormaYaRegistradaSeOmiteSinValidarSusReglas() throws IOException {
    cargarProgramas();
    String archivo = "json/invalidos/norma-temporal-con-regla-del-plan.json";
    importarNormaConClasificacion(archivo, "INFORMATIVA");

    ResultadoDeImportacionDeNormas segunda = importarNorma(archivo);

    assertThat(segunda.creada()).isFalse();
    assertThat(segunda.versionesCreadas()).isZero();
  }

  private long reglaCuenta() {
    return em.createQuery("select count(r) from ReglaEntity r", Long.class).getSingleResult();
  }

  private void cargarProgramas() throws IOException {
    try (InputStream entrada = new ClassPathResource("semilla/programas.json").getInputStream()) {
      programas.importar(
          new String(entrada.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
    }
  }

  private ResultadoDeImportacionDeNormas importarNorma() throws IOException {
    return importarNorma("semilla/acuerdo-003a-2022.json");
  }

  private ResultadoDeImportacionDeNormas importarNorma(String archivo) throws IOException {
    try (InputStream entrada = new ClassPathResource(archivo).getInputStream()) {
      return normas.importar(entrada);
    }
  }

  private ResultadoDeImportacionDeNormas importarNormaConClasificacion(
      String archivo, String clasificacion) throws IOException {
    String json;
    try (InputStream entrada = new ClassPathResource(archivo).getInputStream()) {
      json =
          new String(entrada.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
              .replace("\"DEL_PLAN\"", "\"" + clasificacion + "\"");
    }
    return normas.importar(
        new ByteArrayInputStream(json.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
  }

  private List<VersionEntity> versionesOrdenadas() {
    return versionesTodas().stream()
        .sorted(Comparator.comparingInt(VersionEntity::getNumero))
        .toList();
  }

  private Map<Integer, Integer> reglasPorVersion() {
    Map<Integer, Integer> porNumero = new HashMap<>();
    for (VersionEntity version : versionesTodas()) {
      porNumero.put(version.getNumero(), version.getReglasEnVersion().size());
    }
    return porNumero;
  }

  private Set<UUID> idsDeReglas(VersionEntity version) {
    return version.getReglasEnVersion().stream()
        .map(ReglaEnVersionEntity::getReglaId)
        .collect(Collectors.toSet());
  }

  private Map<UUID, String> estadosPorRegla(VersionEntity version) {
    return version.getReglasEnVersion().stream()
        .collect(
            Collectors.toMap(ReglaEnVersionEntity::getReglaId, ReglaEnVersionEntity::getEstado));
  }

  @Test
  void uc07_ext4c_laMismaNormaConElOrganoEscritoDistintoSeReconoce() throws IOException {
    cargarProgramas();
    importarNorma("semilla/acuerdo-008-2008.json");
    String conOtraEscritura =
        leer("semilla/acuerdo-008-2008.json")
            .replace("Consejo Superior Universitario", "  CONSEJO   superior universitario");

    ResultadoDeImportacionDeNormas segunda = importarTexto(conOtraEscritura);

    assertThat(segunda.creada()).isFalse();
    assertThat(segunda.versionesCreadas()).isZero();
    assertThat(normasGuardadas.count()).isEqualTo(1);
  }

  @Test
  void uc07_ext4c_laMismaNormaConElNumeroEscritoDistintoSeReconoce() throws IOException {
    cargarProgramas();
    importarNorma("semilla/acuerdo-003a-2022.json");
    String conOtraEscritura =
        leer("semilla/acuerdo-003a-2022.json")
            .replace("\"numero\": \"003-A\"", "\"numero\": \"003a\"");

    ResultadoDeImportacionDeNormas segunda = importarTexto(conOtraEscritura);

    assertThat(segunda.creada()).isFalse();
    assertThat(normasGuardadas.count()).isEqualTo(1);
  }

  @Test
  void uc07_paso4_unAlcancePorFacultadSeResuelvePorSuCodigo() throws IOException {
    cargarProgramas();
    String porFacultad =
        leer("semilla/acuerdo-008-2008.json")
            .replace(
                "\"tipo\": \"TODOS\",\n      \"facultades\": [],",
                "\"tipo\": \"FACULTADES\",\n      \"facultades\": [\"ing\"],");

    ResultadoDeImportacionDeNormas resultado = importarTexto(porFacultad);

    assertThat(resultado.creada()).isTrue();
    assertThat(resultado.versionesCreadas()).isEqualTo(1);
    assertThat(normasGuardadas.findAll().get(0).getAlcanceDetalle().facultades())
        .containsExactly("ING");
  }

  @Test
  void uc07_paso4_unAlcancePorFacultadSinProgramasSeRechaza() throws IOException {
    cargarProgramas();
    String porFacultad =
        leer("semilla/acuerdo-008-2008.json")
            .replace(
                "\"tipo\": \"TODOS\",\n      \"facultades\": [],",
                "\"tipo\": \"FACULTADES\",\n      \"facultades\": [\"MED\"],");

    assertThatThrownBy(() -> importarTexto(porFacultad))
        .isInstanceOf(ArchivoDeNormativaInvalidoException.class)
        .hasMessageContaining("no comprende ningún programa");
  }

  private List<ReglaEnVersionEntity> todasLasReglasEnVersion() {
    List<ReglaEnVersionEntity> filas = new ArrayList<>();
    for (VersionEntity version : versionesTodas()) {
      filas.addAll(version.getReglasEnVersion());
    }
    return filas;
  }

  private List<NormaEntity> normasTodas() {
    return em.createQuery("select n from NormaEntity n", NormaEntity.class).getResultList();
  }

  private long normaCuenta() {
    return em.createQuery("select count(n) from NormaEntity n", Long.class).getSingleResult();
  }

  private List<VersionEntity> versionesTodas() {
    return em.createQuery("select v from VersionEntity v", VersionEntity.class).getResultList();
  }

  private long versionCuenta() {
    return em.createQuery("select count(v) from VersionEntity v", Long.class).getSingleResult();
  }
}
