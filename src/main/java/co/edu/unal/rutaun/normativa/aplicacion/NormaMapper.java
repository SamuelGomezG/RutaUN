package co.edu.unal.rutaun.normativa.aplicacion;

import co.edu.unal.rutaun.compartido.NormaId;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.normativa.TipoAlcance;
import co.edu.unal.rutaun.normativa.TipoDeEfecto;
import co.edu.unal.rutaun.normativa.TipoNorma;
import co.edu.unal.rutaun.normativa.dominio.Alcance;
import co.edu.unal.rutaun.normativa.dominio.Facultad;
import co.edu.unal.rutaun.normativa.dominio.IdentificacionNorma;
import co.edu.unal.rutaun.normativa.dominio.NivelDeOrgano;
import co.edu.unal.rutaun.normativa.dominio.Norma;
import co.edu.unal.rutaun.normativa.dominio.Organo;
import co.edu.unal.rutaun.normativa.dominio.Regla;
import co.edu.unal.rutaun.normativa.dominio.Vigencia;
import co.edu.unal.rutaun.normativa.persistencia.AlcanceJson;
import co.edu.unal.rutaun.normativa.persistencia.NormaEntity;
import co.edu.unal.rutaun.normativa.persistencia.ReglaEntity;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Convierte entre la raíz {@link Norma} y su fila {@link NormaEntity}. No guarda estado.
 *
 * <p>TT-04-T3 (#91). Reconstruye con {@link Norma#reconstituir}, así que no genera un identificador
 * nuevo y pasa por las mismas validaciones que una norma creada. Si la base trae un dato inválido,
 * sube la {@link IllegalArgumentException} del dominio.
 *
 * <p>La vigencia se guarda como un momento, en tres columnas: su tipo, su fecha o su periodo. El
 * alcance se guarda como JSON en {@code alcance_detalle}, con las listas ordenadas para que el
 * texto sea estable.
 */
public final class NormaMapper {

  private NormaMapper() {}

  /** Reconstruye la norma que guarda esta fila. */
  public static Norma aDominio(NormaEntity entidad) {
    ArgumentChecks.obligatorio(entidad, "entidad");
    return Norma.reconstituir(
        new NormaId(entidad.getId()),
        new IdentificacionNorma(
            TipoNorma.valueOf(entidad.getTipo()),
            entidad.getNumero(),
            entidad.getAnio(),
            organoADominio(entidad)),
        TipoDeEfecto.valueOf(entidad.getTipoDeEfecto()),
        entidad.getFechaExpedicion(),
        new Vigencia(
            MomentoEnColumnas.aMomento(entidad.getAplicaDesde()),
            Optional.ofNullable(MomentoEnColumnas.aMomento(entidad.getVigenteHasta()))),
        Optional.ofNullable(entidad.getEnlaceRegimenLegal()),
        alcanceADominio(entidad));
  }

  /**
   * Convierte la norma en la fila que se guarda en la base, con sus reglas.
   *
   * <p>Falla con {@link IllegalArgumentException} si la vigencia de la norma está dada por un
   * periodo académico, porque la tabla solo guarda fechas, o si alguna regla declara como fuente
   * otra norma (#143): la regla se guarda dentro de la norma que la contiene y ese dato se perdería
   * en silencio.
   */
  public static NormaEntity aEntidad(Norma norma, List<Regla> reglas) {
    ArgumentChecks.obligatorio(norma, "norma");
    ArgumentChecks.obligatorio(reglas, "reglas");
    List<ReglaEntity> filas = new ArrayList<>(reglas.size());
    for (Regla regla : reglas) {
      ArgumentChecks.obligatorio(regla, "regla");
      if (!norma.id().equals(regla.fuente().norma())) {
        throw new IllegalArgumentException(
            "la regla "
                + regla.id().valor()
                + " tiene como fuente la norma "
                + regla.fuente().norma().valor()
                + " y no la norma "
                + norma.id().valor()
                + " que la contiene");
      }
      filas.add(ReglaMapper.aEntidad(regla));
    }
    return new NormaEntity(
        norma.id().valor(),
        norma.identificacion().tipo().name(),
        norma.identificacion().numero(),
        norma.identificacion().anio(),
        norma.identificacion().organo().nombre(),
        norma.identificacion().organo().nivel().name(),
        norma.identificacion().organo().facultad().map(Facultad::codigo).orElse(null),
        norma.identificacion().organo().clave(),
        norma.tipoDeEfecto().name(),
        norma.fechaExpedicion(),
        MomentoEnColumnas.aColumnas(norma.vigencia().aplicaDesde()),
        norma.vigencia().vigenteHasta().map(MomentoEnColumnas::aColumnas).orElse(null),
        norma.enlaceRegimenLegal().orElse(null),
        norma.alcance().tipo().name(),
        alcanceAJson(norma.alcance()),
        filas);
  }

  private static Organo organoADominio(NormaEntity entidad) {
    return new Organo(
        entidad.getOrganoNombre(),
        NivelDeOrgano.valueOf(entidad.getOrganoNivel()),
        Optional.ofNullable(entidad.getOrganoFacultadCodigo()).map(Facultad::new));
  }

  private static Alcance alcanceADominio(NormaEntity entidad) {
    AlcanceJson json = ArgumentChecks.obligatorio(entidad.getAlcanceDetalle(), "alcanceDetalle");
    if (json.esquema() != AlcanceJson.ESQUEMA) {
      throw new IllegalArgumentException("esquema desconocido: " + json.esquema());
    }
    return new Alcance(
        TipoAlcance.valueOf(entidad.getTipoAlcance()),
        aConjunto(json.facultades(), Facultad::new, "facultades"),
        aConjunto(json.programas(), ProgramaId::new, "programas"),
        aConjunto(json.exclusiones(), ProgramaId::new, "exclusiones"),
        json.texto());
  }

  private static AlcanceJson alcanceAJson(Alcance alcance) {
    return new AlcanceJson(
        AlcanceJson.ESQUEMA,
        alcance.facultades().stream().map(Facultad::codigo).sorted().toList(),
        alcance.programas().stream().map(ProgramaId::valor).sorted().toList(),
        alcance.exclusiones().stream().map(ProgramaId::valor).sorted().toList(),
        alcance.texto());
  }

  private static <T, R> Set<R> aConjunto(List<T> lista, Function<T, R> conversion, String nombre) {
    return ArgumentChecks.copiaSinNulos(lista, nombre).stream()
        .map(conversion)
        .collect(Collectors.toSet());
  }
}
